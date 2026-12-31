-- Cabecera y detalle para armar el PDF del historial web. No guarda el archivo.
-- JSON_ENVIO y JSON_RESPUESTA completan los datos que no tienen columna propia.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_OBTENER_FACTURA_WEB (
    pInIdComplemento IN NUMBER,
    pOutCabecera     OUT SYS_REFCURSOR,
    pOutDetalle      OUT SYS_REFCURSOR,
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
        SELECT COUNT(*)
          INTO lIntExiste
          FROM GANADERO.DFT_MAESTRO_COMPLEMENTO
         WHERE IDENTIFICADOR = pInIdComplemento
           AND COD_MODULO_ORIGEN = 'WEB'
           AND TZ_LOCK = 0;

        IF lIntExiste <> 1 THEN
            pOutCodError := 'WEB021';
            pOutDesError := 'No esta la factura web para el PDF';
            OPEN pOutCabecera FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
            OPEN pOutDetalle FOR SELECT NULL AS DESCRIPCION FROM DUAL WHERE 1 = 0;
            RETURN;
        END IF;

        OPEN pOutCabecera FOR
            SELECT m.IDENTIFICADOR,
                   m.NRO_FACTURA_SIN_FEEL AS NRO_FACTURA_SIN,
                   NVL(s.FECHA_CREACION, m.FECHA_PROCESO_ASIENTO) AS FECHA_CREACION,
                   NVL(s.HORA_CREACION, '00:00:00') AS HORA_CREACION,
                   m.NIT_EMISOR, m.RAZON_SOCIAL_EMISOR, m.MUNICIPIO_SIN,
                   m.DIRECCION_SUCURSAL_SIN_FEEL AS DIRECCION_SUCURSAL_SIN,
                   m.SUCURSAL_SIN, m.COD_PUNTO_VENTA, m.TELEFONO AS CELULAR,
                   m.RAZON_SOCIAL_CLIENTE, m.NUMERO_DOCUMENTO, m.COMPLEMENTO,
                   CASE
                       WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'CI' THEN 1
                       WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'CIEPE' THEN 2
                       WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'PAS' THEN 3
                       WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'OTDPREECPJ' THEN 4
                       WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'NIT' THEN 5
                       WHEN REGEXP_LIKE(m.COD_TIPO_DOCUMENTO_IDENTIDAD, '^[0-9]+$')
                           THEN TO_NUMBER(m.COD_TIPO_DOCUMENTO_IDENTIDAD)
                       ELSE 1
                   END AS COD_TIPO_DOCUMENTO_IDENTIDAD,
                   CASE
                       WHEN REGEXP_LIKE(m.COD_METODO_PAGO, '^[0-9]+$') THEN TO_NUMBER(m.COD_METODO_PAGO)
                       ELSE 0
                   END AS COD_METODO_PAGO,
                   m.USUARIO, m.MONTO_TOTAL, m.MONTO_TOTAL_SUJETO_IVA,
                   CASE
                       WHEN m.COD_MONEDA IN ('2', '2225') THEN 2
                       ELSE 1
                   END AS COD_MONEDA_SIN,
                   m.TIPO_CAMBIO,
                   CAST(NULL AS NUMBER) AS TIPO_CAMBIO_OFICIAL,
                   CAST(NULL AS NUMBER) AS INGRESO_DIFERENCIA_CAMBIO,
                   m.MONTO_TOTAL_MONEDA, m.EMAIL, m.CUF_FEEL AS CUF,
                   m.COD_DOCUMENTO_SECTOR, m.COD_CLIENTE, m.LEYENDA_FEEL AS LEYENDA,
                   m.COD_ESTADO_FACTURA, m.ID_DOC_FISCAL_FEEL,
                   m.NOMBRE_DEUDOR, m.PERIODO_FACTURADO,
                   s.JSON_DATO_ENVIO AS JSON_ENVIO,
                   s.JSON_DATO_RESPUESTA AS JSON_RESPUESTA,
                   m.MONTO_DESCUENTO,
                   'DFT' AS ORIGEN
              FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
             OUTER APPLY (
                    SELECT s.FECHA_CREACION, s.HORA_CREACION, s.JSON_DATO_ENVIO, s.JSON_DATO_RESPUESTA
                      FROM GANADERO.DFT_SOLICITUDES_ENVIO s
                     WHERE s.COD_MAESTRO_COMPLEMENTO = m.IDENTIFICADOR
                       AND s.TZ_LOCK = 0
                     ORDER BY s.IDENTIFICADOR DESC
                     FETCH FIRST 1 ROW ONLY
                   ) s
             WHERE m.IDENTIFICADOR = pInIdComplemento
               AND m.COD_MODULO_ORIGEN = 'WEB'
               AND m.TZ_LOCK = 0;

        OPEN pOutDetalle FOR
            SELECT COD_PRODUCTO AS COD_PRODUCTO_BG, COD_PRODUCTO_SIN, COD_ACT_ECONOMICA, DESCRIPCION,
                   COD_UNIDAD_MEDIDA, CANTIDAD, PRECIO_UNITARIO,
                   MONTO_DESCUENTO AS MONTO_DETALLE_DESCUENTO, MONTO_FACTURABLE
              FROM GANADERO.DFT_DETALLE_COMPLEMENTO
             WHERE COD_MAESTRO_COMPLEMENTO = pInIdComplemento
               AND TZ_LOCK = 0
             ORDER BY IDENTIFICADOR;
        RETURN;
    END IF;

    OPEN pOutCabecera FOR
        SELECT IDENTIFICADOR, NRO_FACTURA_SIN, FECHA_CREACION, HORA_CREACION,
               NIT_EMISOR, RAZON_SOCIAL_EMISOR, MUNICIPIO_SIN, DIRECCION_SUCURSAL_SIN,
               SUCURSAL_SIN, COD_PUNTO_VENTA, CELULAR,
               RAZON_SOCIAL_CLIENTE, NUMERO_DOCUMENTO, COMPLEMENTO, COD_TIPO_DOCUMENTO_IDENTIDAD,
               COD_METODO_PAGO, USUARIO, MONTO_TOTAL, MONTO_TOTAL_SUJETO_IVA,
               COD_MONEDA_SIN, TIPO_CAMBIO, TIPO_CAMBIO_OFICIAL, INGRESO_DIFERENCIA_CAMBIO,
               MONTO_TOTAL_MONEDA, EMAIL, CUF, COD_DOCUMENTO_SECTOR, COD_CLIENTE, LEYENDA,
               c.COD_ESTADO_FACTURA, c.ID_DOC_FISCAL_FEEL,
               CAST(NULL AS VARCHAR2(250)) AS NOMBRE_DEUDOR,
               CAST(NULL AS VARCHAR2(50)) AS PERIODO_FACTURADO,
               (SELECT s.JSON_DATO_ENVIO
                  FROM GANADERO.FAC_SOLICITUDES_ENVIO s
                 WHERE s.COD_CI_FACTURA_COMPLEMENTO = c.IDENTIFICADOR
                   AND s.TZ_LOCK = 0
                 ORDER BY s.IDENTIFICADOR DESC
                 FETCH FIRST 1 ROW ONLY) AS JSON_ENVIO,
               (SELECT s.JSON_DATO_RESPUESTA
                  FROM GANADERO.FAC_SOLICITUDES_ENVIO s
                 WHERE s.COD_CI_FACTURA_COMPLEMENTO = c.IDENTIFICADOR
                   AND s.TZ_LOCK = 0
                 ORDER BY s.IDENTIFICADOR DESC
                 FETCH FIRST 1 ROW ONLY) AS JSON_RESPUESTA,
               c.MONTO_DESCUENTO,
               'CI' AS ORIGEN
          FROM GANADERO.CI_FACTURA_COMPLEMENTO c
         WHERE c.IDENTIFICADOR = pInIdComplemento
           AND USUARIO = 'web'
           AND TZ_LOCK = 0;

    OPEN pOutDetalle FOR
        SELECT COD_PRODUCTO_BG, COD_PRODUCTO_SIN, COD_ACT_ECONOMICA, DESCRIPCION,
               COD_UNIDAD_MEDIDA, CANTIDAD, PRECIO_UNITARIO, MONTO_DETALLE_DESCUENTO, MONTO_FACTURABLE
          FROM GANADERO.CI_FACTURA_LINEA_COMPLEMENTO
         WHERE COD_CI_FACTURA_COM = pInIdComplemento
         ORDER BY ORDINAL;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutCabecera FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
        OPEN pOutDetalle FOR SELECT NULL AS DESCRIPCION FROM DUAL WHERE 1 = 0;
END SPR_OBTENER_FACTURA_WEB;
/
