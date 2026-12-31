-- Historial del canal web. Conexion GANADERO.
-- Selecciona el bloque CREATE OR REPLACE, sin la linea /, y ejecuta con Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_LISTAR_FACTURAS_WEB (
    pInUsuario          IN VARCHAR2,
    pInNitEmisor        IN VARCHAR2,
    pInAntesDe          IN NUMBER,
    pInAntesDeTerceros  IN NUMBER,
    pInFechaDesde       IN VARCHAR2,
    pInFechaHasta       IN VARCHAR2,
    pOutDatos           OUT SYS_REFCURSOR,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
) AS
    lExcError  EXCEPTION;
    lDatDesde  DATE;
    lDatHasta  DATE;
BEGIN
    IF pInUsuario IS NULL OR TRIM(pInUsuario) IS NULL THEN
        pOutCodError := 'WEB005';
        pOutDesError := 'Falta el usuario del historial';
        RAISE lExcError;
    END IF;

    lDatDesde := NULL;
    lDatHasta := NULL;
    IF pInFechaDesde IS NOT NULL AND TRIM(pInFechaDesde) IS NOT NULL THEN
        lDatDesde := TO_DATE(TRIM(pInFechaDesde), 'YYYY-MM-DD');
    END IF;
    IF pInFechaHasta IS NOT NULL AND TRIM(pInFechaHasta) IS NOT NULL THEN
        lDatHasta := TO_DATE(TRIM(pInFechaHasta), 'YYYY-MM-DD');
    END IF;
    IF lDatDesde IS NOT NULL AND lDatHasta IS NOT NULL AND lDatDesde > lDatHasta THEN
        pOutCodError := 'WEB009';
        pOutDesError := 'La fecha desde no puede ser posterior a la fecha hasta';
        RAISE lExcError;
    END IF;

    OPEN pOutDatos FOR
        SELECT identificador, nro_factura_sin, fecha_creacion, hora_creacion,
               nit_emisor, razon_social_emisor, razon_social_cliente, numero_documento,
               complemento, cod_documento_sector, monto_total, cuf, cod_estado_solicitud,
               sucursal_sin, cod_punto_venta, cod_metodo_pago, cod_tipo_documento_identidad,
               email, origen, cod_estado_observacion_sin, descripcion_estado_sin,
               cod_estado_factura, cod_motivo_anulacion, contingencia
          FROM (
                SELECT *
                  FROM (
                SELECT TO_CHAR(c.IDENTIFICADOR) AS IDENTIFICADOR,
                       TO_CHAR(c.NRO_FACTURA_SIN) AS NRO_FACTURA_SIN,
                       CAST(c.FECHA_CREACION AS DATE) AS FECHA_CREACION,
                       TO_CHAR(c.HORA_CREACION) AS HORA_CREACION,
                       TO_CHAR(c.NIT_EMISOR) AS NIT_EMISOR,
                       TO_CHAR(c.RAZON_SOCIAL_EMISOR) AS RAZON_SOCIAL_EMISOR,
                       TO_CHAR(c.RAZON_SOCIAL_CLIENTE) AS RAZON_SOCIAL_CLIENTE,
                       TO_CHAR(c.NUMERO_DOCUMENTO) AS NUMERO_DOCUMENTO,
                       TO_CHAR(c.COMPLEMENTO) AS COMPLEMENTO,
                       TO_CHAR(c.COD_DOCUMENTO_SECTOR) AS COD_DOCUMENTO_SECTOR,
                       TO_CHAR(c.MONTO_TOTAL) AS MONTO_TOTAL,
                       TO_CHAR(c.CUF) AS CUF,
                       TO_CHAR(c.COD_ESTADO_SOLICITUD) AS COD_ESTADO_SOLICITUD,
                       TO_CHAR(c.SUCURSAL_SIN) AS SUCURSAL_SIN,
                       TO_CHAR(c.COD_PUNTO_VENTA) AS COD_PUNTO_VENTA,
                       TO_CHAR(c.COD_METODO_PAGO) AS COD_METODO_PAGO,
                       TO_CHAR(c.COD_TIPO_DOCUMENTO_IDENTIDAD) AS COD_TIPO_DOCUMENTO_IDENTIDAD,
                       TO_CHAR(c.EMAIL) AS EMAIL,
                       'CI' AS ORIGEN,
                       NVL(TO_CHAR(doc.ESTADO_SIN), TO_CHAR(c.COD_ESTADO_OBSERVACION_SIN)) AS COD_ESTADO_OBSERVACION_SIN,
                       CAST(NVL(msg.MENSAJES, doc.CODIGO_DESCRIPCION) AS VARCHAR2(4000)) AS DESCRIPCION_ESTADO_SIN,
                       TO_CHAR(c.COD_ESTADO_FACTURA) AS COD_ESTADO_FACTURA,
                       TO_CHAR(c.COD_MOTIVO_ANULACION) AS COD_MOTIVO_ANULACION,
                       TO_CHAR(c.CONTINGENCIA) AS CONTINGENCIA
                  FROM GANADERO.CI_FACTURA_COMPLEMENTO c
                 OUTER APPLY (
                        SELECT f.ID_DOC_FISCAL, f.ESTADO_SIN, f.CODIGO_DESCRIPCION
                          FROM FACTURACION.F_DOC_FISCAL f
                         WHERE (c.ID_DOC_FISCAL_FEEL > 0 AND f.ID_DOC_FISCAL = c.ID_DOC_FISCAL_FEEL)
                            OR f.ID_EXTERNO = (
                                 SELECT JSON_VALUE(s.JSON_DATO_ENVIO, '$.idDocFiscalERP' RETURNING VARCHAR2(30))
                                   FROM GANADERO.FAC_SOLICITUDES_ENVIO s
                                  WHERE s.COD_CI_FACTURA_COMPLEMENTO = c.IDENTIFICADOR
                                    AND s.TZ_LOCK = 0
                                  ORDER BY s.IDENTIFICADOR DESC
                                  FETCH FIRST 1 ROW ONLY
                               )
                         ORDER BY CASE
                                      WHEN c.ID_DOC_FISCAL_FEEL > 0 AND f.ID_DOC_FISCAL = c.ID_DOC_FISCAL_FEEL THEN 0
                                      ELSE 1
                                  END
                         FETCH FIRST 1 ROW ONLY
                      ) doc
                 OUTER APPLY (
                        SELECT LISTAGG(m.DESCRIPCION, '. ') WITHIN GROUP (ORDER BY m.DESCRIPCION) AS MENSAJES
                          FROM FACTURACION.F_DOC_FISCAL_MENSAJE m
                         WHERE m.ID_DOC_FISCAL = doc.ID_DOC_FISCAL
                      ) msg
                 WHERE c.USUARIO = TRIM(pInUsuario)
                   AND c.TZ_LOCK = 0
                   AND (pInNitEmisor IS NULL OR TRIM(pInNitEmisor) IS NULL
                        OR TO_CHAR(c.NIT_EMISOR) = TRIM(pInNitEmisor))
                   AND (pInAntesDe IS NULL OR c.IDENTIFICADOR < pInAntesDe)
                   AND (lDatDesde IS NULL OR TRUNC(c.FECHA_CREACION) >= lDatDesde)
                   AND (lDatHasta IS NULL OR TRUNC(c.FECHA_CREACION) <= lDatHasta)
                 ORDER BY c.IDENTIFICADOR DESC
                 FETCH FIRST 50 ROWS ONLY
                       )
                UNION ALL
                SELECT *
                  FROM (
                SELECT TO_CHAR(m.IDENTIFICADOR) AS IDENTIFICADOR,
                       TO_CHAR(m.NRO_FACTURA_SIN_FEEL) AS NRO_FACTURA_SIN,
                       CAST(NVL(s.FECHA_CREACION, m.FECHA_PROCESO_ASIENTO) AS DATE) AS FECHA_CREACION,
                       NVL(TO_CHAR(s.HORA_CREACION), '00:00:00') AS HORA_CREACION,
                       TO_CHAR(m.NIT_EMISOR) AS NIT_EMISOR,
                       TO_CHAR(m.RAZON_SOCIAL_EMISOR) AS RAZON_SOCIAL_EMISOR,
                       TO_CHAR(m.RAZON_SOCIAL_CLIENTE) AS RAZON_SOCIAL_CLIENTE,
                       TO_CHAR(m.NUMERO_DOCUMENTO) AS NUMERO_DOCUMENTO,
                       TO_CHAR(m.COMPLEMENTO) AS COMPLEMENTO,
                       TO_CHAR(m.COD_DOCUMENTO_SECTOR) AS COD_DOCUMENTO_SECTOR,
                       TO_CHAR(m.MONTO_TOTAL) AS MONTO_TOTAL,
                       TO_CHAR(m.CUF_FEEL) AS CUF,
                       TO_CHAR(m.COD_ESTADO_SOLICITUD) AS COD_ESTADO_SOLICITUD,
                       TO_CHAR(m.SUCURSAL_SIN) AS SUCURSAL_SIN,
                       TO_CHAR(m.COD_PUNTO_VENTA) AS COD_PUNTO_VENTA,
                       CASE
                           WHEN REGEXP_LIKE(m.COD_METODO_PAGO, '^[0-9]+$') THEN TO_CHAR(m.COD_METODO_PAGO)
                       END AS COD_METODO_PAGO,
                       CASE
                           WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'CI' THEN '1'
                           WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'CIEPE' THEN '2'
                           WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'PAS' THEN '3'
                           WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'OTDPREECPJ' THEN '4'
                           WHEN m.COD_TIPO_DOCUMENTO_IDENTIDAD = 'NIT' THEN '5'
                           WHEN REGEXP_LIKE(m.COD_TIPO_DOCUMENTO_IDENTIDAD, '^[0-9]+$')
                               THEN TO_CHAR(m.COD_TIPO_DOCUMENTO_IDENTIDAD)
                           ELSE '1'
                       END AS COD_TIPO_DOCUMENTO_IDENTIDAD,
                       TO_CHAR(m.EMAIL) AS EMAIL,
                       'DFT' AS ORIGEN,
                       NVL(TO_CHAR(doc.ESTADO_SIN), TO_CHAR(m.COD_ESTADO_OBSERVACION_SIN)) AS COD_ESTADO_OBSERVACION_SIN,
                       CAST(NVL(msg.MENSAJES, doc.CODIGO_DESCRIPCION) AS VARCHAR2(4000)) AS DESCRIPCION_ESTADO_SIN,
                       TO_CHAR(m.COD_ESTADO_FACTURA) AS COD_ESTADO_FACTURA,
                       TO_CHAR(m.COD_MOTIVO_ANULACION) AS COD_MOTIVO_ANULACION,
                       TO_CHAR(m.CONTINGENCIA) AS CONTINGENCIA
                  FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
                 OUTER APPLY (
                        SELECT s.FECHA_CREACION, s.HORA_CREACION
                          FROM GANADERO.DFT_SOLICITUDES_ENVIO s
                         WHERE s.COD_MAESTRO_COMPLEMENTO = m.IDENTIFICADOR
                           AND s.TZ_LOCK = 0
                         ORDER BY s.IDENTIFICADOR DESC
                         FETCH FIRST 1 ROW ONLY
                       ) s
                 OUTER APPLY (
                        SELECT f.ID_DOC_FISCAL, f.ESTADO_SIN, f.CODIGO_DESCRIPCION
                          FROM FACTURACION.F_DOC_FISCAL f
                         WHERE (m.ID_DOC_FISCAL_FEEL > 0 AND f.ID_DOC_FISCAL = m.ID_DOC_FISCAL_FEEL)
                            OR f.ID_EXTERNO = 'T-' || TO_CHAR(m.IDENTIFICADOR)
                         ORDER BY CASE
                                      WHEN m.ID_DOC_FISCAL_FEEL > 0 AND f.ID_DOC_FISCAL = m.ID_DOC_FISCAL_FEEL THEN 0
                                      ELSE 1
                                  END
                         FETCH FIRST 1 ROW ONLY
                      ) doc
                 OUTER APPLY (
                        SELECT LISTAGG(dm.DESCRIPCION, '. ') WITHIN GROUP (ORDER BY dm.DESCRIPCION) AS MENSAJES
                          FROM FACTURACION.F_DOC_FISCAL_MENSAJE dm
                         WHERE dm.ID_DOC_FISCAL = doc.ID_DOC_FISCAL
                      ) msg
                 WHERE m.COD_MODULO_ORIGEN = 'WEB'
                   AND m.TZ_LOCK = 0
                   AND (pInNitEmisor IS NULL OR TRIM(pInNitEmisor) IS NULL
                        OR TO_CHAR(m.NIT_EMISOR) = TRIM(pInNitEmisor))
                   AND (pInAntesDeTerceros IS NULL OR m.IDENTIFICADOR < pInAntesDeTerceros)
                   AND (lDatDesde IS NULL OR TRUNC(NVL(s.FECHA_CREACION, m.FECHA_PROCESO_ASIENTO)) >= lDatDesde)
                   AND (lDatHasta IS NULL OR TRUNC(NVL(s.FECHA_CREACION, m.FECHA_PROCESO_ASIENTO)) <= lDatHasta)
                 ORDER BY m.IDENTIFICADOR DESC
                 FETCH FIRST 50 ROWS ONLY
                       )
               )
         ORDER BY fecha_creacion DESC NULLS LAST, hora_creacion DESC NULLS LAST, identificador DESC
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
