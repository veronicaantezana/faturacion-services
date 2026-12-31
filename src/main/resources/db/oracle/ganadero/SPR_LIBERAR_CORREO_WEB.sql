-- Deshace la reserva de SPR_RESERVAR_CORREO_WEB cuando el correo no se pudo publicar.
-- Resta uno al contador. Si entretanto hubo un reenvio manual, el contador queda en 1 o mas.
-- No hace COMMIT. Lo confirma Java.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_LIBERAR_CORREO_WEB (
    pInIdentificador IN NUMBER,
    pInOrigen        IN VARCHAR2,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lExcError  EXCEPTION;
    lStrOrigen VARCHAR2(10);
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := NULL;
    lStrOrigen   := SUBSTR(UPPER(TRIM(pInOrigen)), 1, 10);

    IF pInIdentificador IS NULL OR lStrOrigen IS NULL OR lStrOrigen NOT IN ('CI', 'DFT') THEN
        pOutCodError := 'WEB051';
        pOutDesError := 'Falta el identificador o el origen del correo';
        RAISE lExcError;
    END IF;

    IF lStrOrigen = 'CI' THEN
        UPDATE GANADERO.CI_FACTURA_COMPLEMENTO
           SET CANT_ENVIO_CORREO = CANT_ENVIO_CORREO - 1
         WHERE IDENTIFICADOR = pInIdentificador
           AND USUARIO = 'web'
           AND TZ_LOCK = 0
           AND CANT_ENVIO_CORREO > 0;
    ELSE
        UPDATE GANADERO.DFT_MAESTRO_COMPLEMENTO
           SET CANT_ENVIO_CORREO = CANT_ENVIO_CORREO - 1
         WHERE IDENTIFICADOR = pInIdentificador
           AND COD_MODULO_ORIGEN = 'WEB'
           AND TZ_LOCK = 0
           AND CANT_ENVIO_CORREO > 0;
    END IF;

    IF SQL%ROWCOUNT <> 1 THEN
        pOutCodError := 'WEB052';
        pOutDesError := 'No hay una reserva de correo para liberar';
        RAISE lExcError;
    END IF;
EXCEPTION
    WHEN lExcError THEN
        NULL;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_LIBERAR_CORREO_WEB;
/
