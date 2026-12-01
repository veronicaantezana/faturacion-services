-- Historial del canal web. Conexion GANADERO.
-- Selecciona el bloque CREATE OR REPLACE, sin la linea /, y ejecuta con Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_LISTAR_FACTURAS_WEB (
    pInUsuario   IN VARCHAR2,
    pInNitEmisor IN VARCHAR2,
    pInAntesDe   IN NUMBER,
    pOutDatos    OUT SYS_REFCURSOR,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
) AS
    lExcError EXCEPTION;
BEGIN
    IF pInUsuario IS NULL OR TRIM(pInUsuario) IS NULL THEN
        pOutCodError := 'WEB005';
        pOutDesError := 'Falta el usuario del historial';
        RAISE lExcError;
    END IF;

    OPEN pOutDatos FOR
        SELECT c.IDENTIFICADOR,
               c.NRO_FACTURA_SIN,
               c.FECHA_CREACION,
               c.HORA_CREACION,
               c.NIT_EMISOR,
               c.RAZON_SOCIAL_EMISOR,
               c.RAZON_SOCIAL_CLIENTE,
               c.NUMERO_DOCUMENTO,
               c.COMPLEMENTO,
               c.COD_DOCUMENTO_SECTOR,
               c.MONTO_TOTAL,
               c.CUF,
               c.COD_ESTADO_SOLICITUD,
               c.SUCURSAL_SIN,
               c.COD_PUNTO_VENTA,
               c.COD_METODO_PAGO,
               c.COD_TIPO_DOCUMENTO_IDENTIDAD,
               c.EMAIL
          FROM GANADERO.CI_FACTURA_COMPLEMENTO c
         WHERE c.USUARIO = TRIM(pInUsuario)
           AND c.TZ_LOCK = 0
           AND (pInNitEmisor IS NULL OR TRIM(pInNitEmisor) IS NULL
                OR TO_CHAR(c.NIT_EMISOR) = TRIM(pInNitEmisor))
           AND (pInAntesDe IS NULL OR c.IDENTIFICADOR < pInAntesDe)
         ORDER BY c.IDENTIFICADOR DESC
         FETCH FIRST 50 ROWS ONLY;

    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN lExcError THEN
        OPEN pOutDatos FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
END SPR_LISTAR_FACTURAS_WEB;
/
