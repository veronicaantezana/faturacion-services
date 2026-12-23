-- Facturas del canal web que FEEL asocio a un evento significativo.
-- El id esta en FACTURACION.F_DOC_FISCAL.ID_EVENTO, no en COD_EVENTO_SIGNIF.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_LISTAR_FACTURAS_EVENTO_FEEL (
    pInIdEvento  IN NUMBER,
    pOutDatos    OUT SYS_REFCURSOR,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
) AS
    lExcError EXCEPTION;
BEGIN
    IF pInIdEvento IS NULL OR pInIdEvento <= 0 THEN
        pOutCodError := 'WEB022';
        pOutDesError := 'Falta el id del evento';
        RAISE lExcError;
    END IF;

    OPEN pOutDatos FOR
        SELECT *
          FROM (
        SELECT TO_CHAR(c.IDENTIFICADOR) AS IDENTIFICADOR,
               TO_CHAR(c.NRO_FACTURA_SIN) AS NRO_FACTURA_SIN,
               TO_CHAR(c.SUCURSAL_SIN) AS SUCURSAL_SIN,
               TO_CHAR(c.RAZON_SOCIAL_CLIENTE) AS CLIENTE,
               TO_CHAR(c.MONTO_TOTAL) AS MONTO_TOTAL,
               TO_CHAR(c.CUF) AS CUF,
               TO_CHAR(f.ESTADO) AS ESTADO_FEEL,
               TO_CHAR(f.ESTADO_SIN) AS ESTADO_SIN,
               TO_CHAR(c.CONTINGENCIA) AS CONTINGENCIA,
               'CI' AS ORIGEN,
               TO_CHAR(c.EMAIL) AS EMAIL,
               TO_CHAR(NVL(c.CANT_ENVIO_CORREO, 0)) AS CANT_ENVIO_CORREO
          FROM FACTURACION.F_DOC_FISCAL f
          JOIN GANADERO.CI_FACTURA_COMPLEMENTO c
            ON c.ID_DOC_FISCAL_FEEL = f.ID_DOC_FISCAL
           AND c.USUARIO = 'web'
           AND c.TZ_LOCK = 0
         WHERE f.ID_EVENTO = pInIdEvento
        UNION ALL
        SELECT TO_CHAR(m.IDENTIFICADOR) AS IDENTIFICADOR,
               TO_CHAR(m.NRO_FACTURA_SIN_FEEL) AS NRO_FACTURA_SIN,
               TO_CHAR(m.SUCURSAL_SIN) AS SUCURSAL_SIN,
               TO_CHAR(m.RAZON_SOCIAL_CLIENTE) AS CLIENTE,
               TO_CHAR(m.MONTO_TOTAL) AS MONTO_TOTAL,
               TO_CHAR(m.CUF_FEEL) AS CUF,
               TO_CHAR(f.ESTADO) AS ESTADO_FEEL,
               TO_CHAR(f.ESTADO_SIN) AS ESTADO_SIN,
               TO_CHAR(m.CONTINGENCIA) AS CONTINGENCIA,
               'DFT' AS ORIGEN,
               TO_CHAR(m.EMAIL) AS EMAIL,
               TO_CHAR(NVL(m.CANT_ENVIO_CORREO, 0)) AS CANT_ENVIO_CORREO
          FROM FACTURACION.F_DOC_FISCAL f
          JOIN GANADERO.DFT_MAESTRO_COMPLEMENTO m
            ON m.ID_DOC_FISCAL_FEEL = f.ID_DOC_FISCAL
           AND m.COD_MODULO_ORIGEN = 'WEB'
           AND m.TZ_LOCK = 0
         WHERE f.ID_EVENTO = pInIdEvento
               )
         ORDER BY TO_NUMBER(IDENTIFICADOR) DESC;

    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN lExcError THEN
        OPEN pOutDatos FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
END SPR_LISTAR_FACTURAS_EVENTO_FEEL;
/
