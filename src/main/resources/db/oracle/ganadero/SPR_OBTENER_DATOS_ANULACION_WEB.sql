-- Datos para anular una factura web. No cambia la fila.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_OBTENER_DATOS_ANULACION_WEB (
    pInIdComplemento IN NUMBER,
    pOutDatos        OUT SYS_REFCURSOR,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lIntExiste NUMBER(5);
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := NULL;

    SELECT COUNT(*)
      INTO lIntExiste
      FROM GANADERO.CI_FACTURA_COMPLEMENTO
     WHERE IDENTIFICADOR = pInIdComplemento
       AND USUARIO = 'web'
       AND TZ_LOCK = 0;

    IF lIntExiste <> 1 THEN
        pOutCodError := 'WEB030';
        pOutDesError := 'No esta la factura web para anular';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    OPEN pOutDatos FOR
        SELECT c.NIT_EMISOR,
               c.CUF,
               c.NRO_FACTURA_SIN,
               c.COD_DOCUMENTO_SECTOR,
               c.COD_ESTADO_SOLICITUD,
               c.COD_ESTADO_FACTURA,
               c.COD_MOTIVO_ANULACION,
               (
                   SELECT JSON_DATO_ENVIO
                     FROM (
                           SELECT s.JSON_DATO_ENVIO
                             FROM GANADERO.FAC_SOLICITUDES_ENVIO s
                            WHERE s.COD_CI_FACTURA_COMPLEMENTO = c.IDENTIFICADOR
                              AND s.TZ_LOCK = 0
                            ORDER BY s.IDENTIFICADOR DESC
                          )
                    WHERE ROWNUM = 1
               ) AS JSON_DATO_ENVIO
          FROM GANADERO.CI_FACTURA_COMPLEMENTO c
         WHERE c.IDENTIFICADOR = pInIdComplemento
           AND c.USUARIO = 'web'
           AND c.TZ_LOCK = 0;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
END SPR_OBTENER_DATOS_ANULACION_WEB;
/
