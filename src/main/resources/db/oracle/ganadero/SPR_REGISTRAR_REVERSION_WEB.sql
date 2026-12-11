-- Quita el estado A y conserva el motivo. El motivo distinto de cero impide anular otra vez.
-- No hace COMMIT. Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_REGISTRAR_REVERSION_WEB (
    pInIdComplemento IN NUMBER,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lIntFilas NUMBER(5);
BEGIN
    UPDATE GANADERO.CI_FACTURA_COMPLEMENTO
       SET COD_ESTADO_FACTURA = 'P',
           FECHA_MODIFICACION = TRUNC(SYSDATE),
           HORA_MODIFICACION = TO_CHAR(SYSDATE, 'HH24:MI:SS')
     WHERE IDENTIFICADOR = pInIdComplemento
       AND USUARIO = 'web'
       AND TZ_LOCK = 0
       AND COD_ESTADO_FACTURA = 'A'
       AND NVL(COD_MOTIVO_ANULACION, 0) <> 0
       AND CUF IS NOT NULL;

    lIntFilas := SQL%ROWCOUNT;
    IF lIntFilas <> 1 THEN
        pOutCodError := 'WEB045';
        pOutDesError := 'La factura web no quedo revertida';
        RETURN;
    END IF;

    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_REGISTRAR_REVERSION_WEB;
/
