-- Reserva el correo automatico de una factura del canal web antes de publicarlo.
-- Pasa CANT_ENVIO_CORREO de 0 a 1 solo si sigue en 0 y el SIN tiene 908.
-- pOutReservado = 1 cuando esta llamada tomo la factura; 0 cuando ya la tomo otra.
-- No hace COMMIT. Lo confirma Java.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_RESERVAR_CORREO_WEB (
    pInIdentificador IN NUMBER,
    pInOrigen        IN VARCHAR2,
    pOutReservado    OUT NUMBER,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lExcError  EXCEPTION;
    lStrOrigen VARCHAR2(10);
BEGIN
    pOutReservado := 0;
    pOutCodError  := 'COD000';
    pOutDesError  := NULL;
    lStrOrigen    := SUBSTR(UPPER(TRIM(pInOrigen)), 1, 10);

    IF pInIdentificador IS NULL OR lStrOrigen IS NULL OR lStrOrigen NOT IN ('CI', 'DFT') THEN
        pOutCodError := 'WEB051';
        pOutDesError := 'Falta el identificador o el origen del correo';
        RAISE lExcError;
    END IF;

    IF lStrOrigen = 'CI' THEN
        UPDATE GANADERO.CI_FACTURA_COMPLEMENTO c
           SET c.CANT_ENVIO_CORREO = 1
         WHERE c.IDENTIFICADOR = pInIdentificador
           AND c.USUARIO = 'web'
           AND c.TZ_LOCK = 0
           AND c.CANT_ENVIO_CORREO = 0
           AND NVL(c.COD_ESTADO_FACTURA, 'P') <> 'A'
           AND EXISTS (
                SELECT 1
                  FROM FACTURACION.F_DOC_FISCAL f
                 WHERE f.ID_DOC_FISCAL = c.ID_DOC_FISCAL_FEEL
                   AND TRIM(TO_CHAR(f.ESTADO_SIN)) = '908'
           );
    ELSE
        UPDATE GANADERO.DFT_MAESTRO_COMPLEMENTO m
           SET m.CANT_ENVIO_CORREO = 1
         WHERE m.IDENTIFICADOR = pInIdentificador
           AND m.COD_MODULO_ORIGEN = 'WEB'
           AND m.TZ_LOCK = 0
           AND m.CANT_ENVIO_CORREO = 0
           AND NVL(m.COD_ESTADO_FACTURA, 'P') <> 'A'
           AND EXISTS (
                SELECT 1
                  FROM FACTURACION.F_DOC_FISCAL f
                 WHERE f.ID_DOC_FISCAL = m.ID_DOC_FISCAL_FEEL
                   AND TRIM(TO_CHAR(f.ESTADO_SIN)) = '908'
           );
    END IF;

    pOutReservado := CASE WHEN SQL%ROWCOUNT = 1 THEN 1 ELSE 0 END;
EXCEPTION
    WHEN lExcError THEN
        pOutReservado := 0;
    WHEN OTHERS THEN
        pOutReservado := 0;
        pOutCodError  := TO_CHAR(SQLCODE);
        pOutDesError  := SQLERRM;
END SPR_RESERVAR_CORREO_WEB;
/
