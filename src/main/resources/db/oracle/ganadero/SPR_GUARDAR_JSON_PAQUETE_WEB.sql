-- Guarda el JSON que el worker enviara a FEEL. Solicitudes C de contingencia o M de lote.
-- Procedimiento suelto del esquema GANADERO. No hace COMMIT. Lo confirma Java.
-- En DBeaver, conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_GUARDAR_JSON_PAQUETE_WEB (
    pInOrigen        IN VARCHAR2,
    pInNroSolicitud  IN NUMBER,
    pInJsonEnvio     IN CLOB,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lExcError EXCEPTION;
    lIntFilas NUMBER(5);
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := NULL;

    IF pInOrigen IS NULL OR pInNroSolicitud IS NULL OR pInJsonEnvio IS NULL THEN
        pOutCodError := 'WEB030';
        pOutDesError := 'Faltan el origen, la solicitud o el JSON de envio';
        RAISE lExcError;
    END IF;

    IF pInOrigen = 'CI' THEN
        UPDATE GANADERO.FAC_SOLICITUDES_ENVIO s
           SET JSON_DATO_ENVIO = pInJsonEnvio
         WHERE s.IDENTIFICADOR = pInNroSolicitud
           AND s.COD_ESTADO IN ('C', 'M')
           AND s.TZ_LOCK = 0
           AND EXISTS (
                 SELECT 1
                   FROM GANADERO.CI_FACTURA_COMPLEMENTO c
                  WHERE c.IDENTIFICADOR = s.COD_CI_FACTURA_COMPLEMENTO
                    AND c.USUARIO = 'web'
                    AND ((s.COD_ESTADO = 'C' AND c.CONTINGENCIA = 1)
                      OR (s.COD_ESTADO = 'M' AND c.ES_LOTE = 1))
                    AND c.TZ_LOCK = 0
               );
    ELSIF pInOrigen = 'DFT' THEN
        UPDATE GANADERO.DFT_SOLICITUDES_ENVIO s
           SET JSON_DATO_ENVIO = pInJsonEnvio
         WHERE s.IDENTIFICADOR = pInNroSolicitud
           AND s.COD_ESTADO IN ('C', 'M')
           AND s.TZ_LOCK = 0
           AND EXISTS (
                 SELECT 1
                   FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
                  WHERE m.IDENTIFICADOR = s.COD_MAESTRO_COMPLEMENTO
                    AND m.USUARIO = 'web'
                    AND m.COD_MODULO_ORIGEN = 'WEB'
                    AND ((s.COD_ESTADO = 'C' AND m.CONTINGENCIA = 1)
                      OR (s.COD_ESTADO = 'M' AND m.ES_LOTE = 1))
                    AND m.TZ_LOCK = 0
               );
    ELSE
        pOutCodError := 'WEB031';
        pOutDesError := 'El origen del paquete solo puede ser CI o DFT';
        RAISE lExcError;
    END IF;

    lIntFilas := SQL%ROWCOUNT;
    IF lIntFilas <> 1 THEN
        pOutCodError := 'WEB032';
        pOutDesError := 'No esta la solicitud C o M de este canal para guardar el JSON';
        RAISE lExcError;
    END IF;
EXCEPTION
    WHEN lExcError THEN
        NULL;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_GUARDAR_JSON_PAQUETE_WEB;
/
