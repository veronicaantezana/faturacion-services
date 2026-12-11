-- Quita el estado A del sector educativo y conserva el motivo.
-- No hace COMMIT. Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_REGISTRAR_REVERSION_TERCEROS (
    pInIdMaestro IN NUMBER,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
) AS
    lIntFilas NUMBER(5);
BEGIN
    UPDATE GANADERO.DFT_MAESTRO_COMPLEMENTO
       SET COD_ESTADO_FACTURA = 'P'
     WHERE IDENTIFICADOR = pInIdMaestro
       AND COD_MODULO_ORIGEN = 'WEB'
       AND COD_DOCUMENTO_SECTOR = 11
       AND TZ_LOCK = 0
       AND COD_ESTADO_FACTURA = 'A'
       AND NVL(COD_MOTIVO_ANULACION, 0) <> 0
       AND CUF_FEEL IS NOT NULL;

    lIntFilas := SQL%ROWCOUNT;
    IF lIntFilas <> 1 THEN
        pOutCodError := 'TER045';
        pOutDesError := 'La factura de terceros no quedo revertida';
        RETURN;
    END IF;

    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_REGISTRAR_REVERSION_TERCEROS;
/
