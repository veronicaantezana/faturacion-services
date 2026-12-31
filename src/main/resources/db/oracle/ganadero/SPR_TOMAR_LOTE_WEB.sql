-- Toma solicitudes M de lote de este canal y las pasa a T.
-- No hace COMMIT. Lo confirma Java.
-- En DBeaver, conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_TOMAR_LOTE_WEB (
    pInCantidad   IN NUMBER,
    pOutDatos     OUT SYS_REFCURSOR,
    pOutCodError  OUT VARCHAR2,
    pOutDesError  OUT VARCHAR2
) AS
    lIntCantidad NUMBER(5);
    lStrTomadas  VARCHAR2(4000);
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := NULL;
    lIntCantidad := NVL(pInCantidad, 50);
    IF lIntCantidad < 1 THEN
        lIntCantidad := 50;
    END IF;
    lStrTomadas := ',';

    FOR fila IN (
        SELECT origen, nro_solicitud
          FROM (
                SELECT origen, nro_solicitud
                  FROM (
                        SELECT 'CI' AS origen, s.IDENTIFICADOR AS nro_solicitud
                          FROM GANADERO.FAC_SOLICITUDES_ENVIO s
                          JOIN GANADERO.CI_FACTURA_COMPLEMENTO c
                            ON c.IDENTIFICADOR = s.COD_CI_FACTURA_COMPLEMENTO
                         WHERE s.COD_ESTADO = 'M'
                           AND s.TZ_LOCK = 0
                           AND s.JSON_DATO_ENVIO IS NOT NULL
                           AND c.USUARIO = 'web'
                           AND c.ES_LOTE = 1
                           AND c.TZ_LOCK = 0
                        UNION ALL
                        SELECT 'DFT' AS origen, s.IDENTIFICADOR AS nro_solicitud
                          FROM GANADERO.DFT_SOLICITUDES_ENVIO s
                          JOIN GANADERO.DFT_MAESTRO_COMPLEMENTO m
                            ON m.IDENTIFICADOR = s.COD_MAESTRO_COMPLEMENTO
                         WHERE s.COD_ESTADO = 'M'
                           AND s.TZ_LOCK = 0
                           AND s.JSON_DATO_ENVIO IS NOT NULL
                           AND m.USUARIO = 'web'
                           AND m.COD_MODULO_ORIGEN = 'WEB'
                           AND m.ES_LOTE = 1
                           AND m.TZ_LOCK = 0
                       )
                 ORDER BY nro_solicitud
               )
         WHERE ROWNUM <= lIntCantidad
    ) LOOP
        IF fila.origen = 'CI' THEN
            UPDATE GANADERO.FAC_SOLICITUDES_ENVIO
               SET COD_ESTADO = 'T',
                   COD_ERROR = 'LOT'
             WHERE IDENTIFICADOR = fila.nro_solicitud
               AND COD_ESTADO = 'M';
        ELSE
            UPDATE GANADERO.DFT_SOLICITUDES_ENVIO
               SET COD_ESTADO = 'T',
                   COD_ERROR = 'LOT'
             WHERE IDENTIFICADOR = fila.nro_solicitud
               AND COD_ESTADO = 'M';
        END IF;
        IF SQL%ROWCOUNT = 1 THEN
            lStrTomadas := lStrTomadas || fila.nro_solicitud || ',';
        END IF;
    END LOOP;

    OPEN pOutDatos FOR
        SELECT origen, id_factura, nro_solicitud, json_envio
          FROM (
                SELECT origen, id_factura, nro_solicitud, json_envio
                  FROM (
                        SELECT 'CI' AS origen,
                               s.COD_CI_FACTURA_COMPLEMENTO AS id_factura,
                               s.IDENTIFICADOR AS nro_solicitud,
                               s.JSON_DATO_ENVIO AS json_envio
                          FROM GANADERO.FAC_SOLICITUDES_ENVIO s
                          JOIN GANADERO.CI_FACTURA_COMPLEMENTO c
                            ON c.IDENTIFICADOR = s.COD_CI_FACTURA_COMPLEMENTO
                         WHERE s.COD_ESTADO = 'T'
                           AND s.COD_ERROR = 'LOT'
                           AND INSTR(lStrTomadas, ',' || s.IDENTIFICADOR || ',') > 0
                           AND s.TZ_LOCK = 0
                           AND s.JSON_DATO_ENVIO IS NOT NULL
                           AND c.USUARIO = 'web'
                           AND c.ES_LOTE = 1
                           AND c.TZ_LOCK = 0
                        UNION ALL
                        SELECT 'DFT' AS origen,
                               s.COD_MAESTRO_COMPLEMENTO AS id_factura,
                               s.IDENTIFICADOR AS nro_solicitud,
                               s.JSON_DATO_ENVIO AS json_envio
                          FROM GANADERO.DFT_SOLICITUDES_ENVIO s
                          JOIN GANADERO.DFT_MAESTRO_COMPLEMENTO m
                            ON m.IDENTIFICADOR = s.COD_MAESTRO_COMPLEMENTO
                         WHERE s.COD_ESTADO = 'T'
                           AND s.COD_ERROR = 'LOT'
                           AND INSTR(lStrTomadas, ',' || s.IDENTIFICADOR || ',') > 0
                           AND s.TZ_LOCK = 0
                           AND s.JSON_DATO_ENVIO IS NOT NULL
                           AND m.USUARIO = 'web'
                           AND m.COD_MODULO_ORIGEN = 'WEB'
                           AND m.ES_LOTE = 1
                           AND m.TZ_LOCK = 0
                       )
                 ORDER BY nro_solicitud
               )
         WHERE ROWNUM <= lIntCantidad;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS origen FROM DUAL WHERE 1 = 0;
END SPR_TOMAR_LOTE_WEB;
/
