-- Marca la factura de terceros como anulada despues de que FEEL acepto la anulacion.
-- No inserta DFT_SOLICITUDES_ANULACION: esa tabla la toma el worker del paquete.
-- No hace COMMIT. Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_REGISTRAR_ANULACION_TERCEROS (
    pInIdMaestro    IN NUMBER,
    pInCodigoMotivo IN NUMBER,
    pOutCodError    OUT VARCHAR2,
    pOutDesError    OUT VARCHAR2
) AS
    lIntFilas NUMBER(5);
BEGIN
    IF pInCodigoMotivo IS NULL OR pInCodigoMotivo <= 0 THEN
        pOutCodError := 'TER037';
        pOutDesError := 'Falta el motivo de anulacion';
        RETURN;
    END IF;

    UPDATE GANADERO.DFT_MAESTRO_COMPLEMENTO
       SET COD_MOTIVO_ANULACION = pInCodigoMotivo,
           COD_ESTADO_FACTURA = 'A'
     WHERE IDENTIFICADOR = pInIdMaestro
       AND COD_MODULO_ORIGEN = 'WEB'
       AND COD_DOCUMENTO_SECTOR = 11
       AND TZ_LOCK = 0
       AND COD_ESTADO_SOLICITUD = 'E'
       AND CUF_FEEL IS NOT NULL
       AND NVL(COD_ESTADO_FACTURA, 'P') <> 'A'
       AND NVL(COD_MOTIVO_ANULACION, 0) = 0;

    lIntFilas := SQL%ROWCOUNT;
    IF lIntFilas <> 1 THEN
        pOutCodError := 'TER038';
        pOutDesError := 'La factura de terceros no quedo marcada como anulada';
        RETURN;
    END IF;

    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_REGISTRAR_ANULACION_TERCEROS;
/
