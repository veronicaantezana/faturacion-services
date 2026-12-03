-- Lee el JSON armado para FEEL y la respuesta guardada.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_OBTENER_ENVIO_WEB (
    pInIdComplemento  IN NUMBER,
    pOutJsonEnvio     OUT CLOB,
    pOutJsonRespuesta OUT CLOB,
    pOutCodError      OUT VARCHAR2,
    pOutDesError      OUT VARCHAR2
) AS
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := NULL;
    pOutJsonEnvio := NULL;
    pOutJsonRespuesta := NULL;

    SELECT s.JSON_DATO_ENVIO, s.JSON_DATO_RESPUESTA
      INTO pOutJsonEnvio, pOutJsonRespuesta
      FROM GANADERO.FAC_SOLICITUDES_ENVIO s
      JOIN GANADERO.CI_FACTURA_COMPLEMENTO c
        ON c.IDENTIFICADOR = s.COD_CI_FACTURA_COMPLEMENTO
     WHERE c.IDENTIFICADOR = pInIdComplemento
       AND c.USUARIO = 'web'
       AND c.TZ_LOCK = 0
       AND s.TZ_LOCK = 0
     ORDER BY s.IDENTIFICADOR DESC
     FETCH FIRST 1 ROW ONLY;
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        BEGIN
            SELECT s.JSON_DATO_ENVIO, s.JSON_DATO_RESPUESTA
              INTO pOutJsonEnvio, pOutJsonRespuesta
              FROM GANADERO.DFT_SOLICITUDES_ENVIO s
              JOIN GANADERO.DFT_MAESTRO_COMPLEMENTO m
                ON m.IDENTIFICADOR = s.COD_MAESTRO_COMPLEMENTO
             WHERE m.IDENTIFICADOR = pInIdComplemento
               AND m.COD_MODULO_ORIGEN = 'WEB'
               AND m.TZ_LOCK = 0
               AND s.TZ_LOCK = 0
             ORDER BY s.IDENTIFICADOR DESC
             FETCH FIRST 1 ROW ONLY;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                pOutCodError := 'WEB020';
                pOutDesError := 'No esta el envio de esa factura web';
        END;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_OBTENER_ENVIO_WEB;
/
