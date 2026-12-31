-- Devuelve a M una solicitud T de lote de este canal cuando FEEL no respondio.
-- No hace COMMIT. Lo confirma Java.
-- En DBeaver, conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_DEVOLVER_LOTE_WEB (
    pInOrigen        IN VARCHAR2,
    pInNroSolicitud  IN NUMBER,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lExcError EXCEPTION;
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := NULL;

    IF pInOrigen IS NULL OR pInNroSolicitud IS NULL THEN
        pOutCodError := 'WEB033';
        pOutDesError := 'Faltan el origen o la solicitud';
        RAISE lExcError;
    END IF;

    IF pInOrigen = 'CI' THEN
        UPDATE GANADERO.FAC_SOLICITUDES_ENVIO s
           SET COD_ESTADO = 'M',
               COD_ERROR = NULL
         WHERE s.IDENTIFICADOR = pInNroSolicitud
           AND s.COD_ESTADO = 'T'
           AND s.COD_ERROR = 'LOT'
           AND s.TZ_LOCK = 0
           AND EXISTS (
                 SELECT 1
                   FROM GANADERO.CI_FACTURA_COMPLEMENTO c
                  WHERE c.IDENTIFICADOR = s.COD_CI_FACTURA_COMPLEMENTO
                    AND c.USUARIO = 'web'
                    AND c.ES_LOTE = 1
                    AND c.TZ_LOCK = 0
               );
    ELSIF pInOrigen = 'DFT' THEN
        UPDATE GANADERO.DFT_SOLICITUDES_ENVIO s
           SET COD_ESTADO = 'M',
               COD_ERROR = NULL
         WHERE s.IDENTIFICADOR = pInNroSolicitud
           AND s.COD_ESTADO = 'T'
           AND s.COD_ERROR = 'LOT'
           AND s.TZ_LOCK = 0
           AND EXISTS (
                 SELECT 1
                   FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
                  WHERE m.IDENTIFICADOR = s.COD_MAESTRO_COMPLEMENTO
                    AND m.USUARIO = 'web'
                    AND m.COD_MODULO_ORIGEN = 'WEB'
                    AND m.ES_LOTE = 1
                    AND m.TZ_LOCK = 0
               );
    ELSE
        pOutCodError := 'WEB031';
        pOutDesError := 'El origen del lote solo puede ser CI o DFT';
        RAISE lExcError;
    END IF;
EXCEPTION
    WHEN lExcError THEN
        NULL;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_DEVOLVER_LOTE_WEB;
/
