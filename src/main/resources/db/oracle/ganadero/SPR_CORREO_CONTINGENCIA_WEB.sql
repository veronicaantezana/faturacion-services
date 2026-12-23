-- Correo de facturas web que salieron de contingencia y el SIN dejo 908.
-- Sectores de CI_FACTURA_COMPLEMENTO y el educativo en DFT_MAESTRO_COMPLEMENTO.
-- 904 y 902 no entran.
-- Conexion GANADERO. Cada bloque CREATE OR REPLACE se selecciona sin la linea / y Ctrl+Enter.
-- No hace COMMIT. Lo confirma Java.
--
-- Primero, una sola vez, el contador que ya existe en CI_FACTURA_COMPLEMENTO:
-- ALTER TABLE GANADERO.DFT_MAESTRO_COMPLEMENTO ADD (CANT_ENVIO_CORREO NUMBER(5) DEFAULT 0);
--
-- Despues, para que la busqueda no recorra todo el libro:
-- CREATE INDEX GANADERO.IX_CI_CORREO_CONTINGENCIA
--     ON GANADERO.CI_FACTURA_COMPLEMENTO (CONTINGENCIA, CANT_ENVIO_CORREO, USUARIO, TZ_LOCK);
-- CREATE INDEX GANADERO.IX_DFT_CORREO_CONTINGENCIA
--     ON GANADERO.DFT_MAESTRO_COMPLEMENTO (CONTINGENCIA, CANT_ENVIO_CORREO, COD_MODULO_ORIGEN, TZ_LOCK);

CREATE OR REPLACE PROCEDURE GANADERO.SPR_MARCAR_CONTINGENCIA_TERCEROS (
    pInIdMaestro IN NUMBER,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
) AS
BEGIN
    UPDATE GANADERO.DFT_MAESTRO_COMPLEMENTO
       SET CONTINGENCIA = 1
     WHERE IDENTIFICADOR = pInIdMaestro
       AND COD_MODULO_ORIGEN = 'WEB'
       AND TZ_LOCK = 0;
    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_MARCAR_CONTINGENCIA_TERCEROS;
/

CREATE OR REPLACE PROCEDURE GANADERO.SPR_MARCAR_CORREO_WEB (
    pInIdentificador IN NUMBER,
    pInOrigen        IN VARCHAR2,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lStrOrigen VARCHAR2(10);
BEGIN
    lStrOrigen := UPPER(TRIM(pInOrigen));
    IF lStrOrigen = 'DFT' THEN
        UPDATE GANADERO.DFT_MAESTRO_COMPLEMENTO
           SET CANT_ENVIO_CORREO = NVL(CANT_ENVIO_CORREO, 0) + 1
         WHERE IDENTIFICADOR = pInIdentificador
           AND COD_MODULO_ORIGEN = 'WEB'
           AND TZ_LOCK = 0;
    ELSE
        UPDATE GANADERO.CI_FACTURA_COMPLEMENTO
           SET CANT_ENVIO_CORREO = NVL(CANT_ENVIO_CORREO, 0) + 1
         WHERE IDENTIFICADOR = pInIdentificador
           AND USUARIO = 'web'
           AND TZ_LOCK = 0;
    END IF;
    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_MARCAR_CORREO_WEB;
/

CREATE OR REPLACE PROCEDURE GANADERO.SPR_LISTAR_CORREOS_CONTINGENCIA (
    pOutDatos    OUT SYS_REFCURSOR,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
) AS
BEGIN
    OPEN pOutDatos FOR
        SELECT IDENTIFICADOR, ORIGEN
          FROM (
                SELECT c.IDENTIFICADOR, 'CI' AS ORIGEN
                  FROM GANADERO.CI_FACTURA_COMPLEMENTO c
                  JOIN FACTURACION.F_DOC_FISCAL f
                    ON f.ID_DOC_FISCAL = c.ID_DOC_FISCAL_FEEL
                 WHERE c.CONTINGENCIA = 1
                   AND c.CANT_ENVIO_CORREO = 0
                   AND c.USUARIO = 'web'
                   AND c.TZ_LOCK = 0
                   AND c.EMAIL IS NOT NULL
                   AND TRIM(c.EMAIL) IS NOT NULL
                   AND TO_CHAR(f.ESTADO_SIN) = '908'
                UNION ALL
                SELECT m.IDENTIFICADOR, 'DFT' AS ORIGEN
                  FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
                  JOIN FACTURACION.F_DOC_FISCAL f
                    ON f.ID_DOC_FISCAL = m.ID_DOC_FISCAL_FEEL
                 WHERE m.CONTINGENCIA = 1
                   AND m.CANT_ENVIO_CORREO = 0
                   AND m.COD_MODULO_ORIGEN = 'WEB'
                   AND m.TZ_LOCK = 0
                   AND m.EMAIL IS NOT NULL
                   AND TRIM(m.EMAIL) IS NOT NULL
                   AND TO_CHAR(f.ESTADO_SIN) = '908'
               )
         ORDER BY IDENTIFICADOR
         FETCH FIRST 100 ROWS ONLY;
    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
END SPR_LISTAR_CORREOS_CONTINGENCIA;
/
