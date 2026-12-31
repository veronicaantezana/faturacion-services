-- Facturas emitidas desde el canal web que esperan su correo automatico.
-- Solo toma filas del canal web: USUARIO = 'web' en CI_FACTURA_COMPLEMENTO
-- y COD_MODULO_ORIGEN = 'WEB' en DFT_MAESTRO_COMPLEMENTO.
-- Solo toma facturas que el SIN valido con 908, con CUF y con correo del cliente.
-- Contingencia: sin limite de fecha, igual que SPR_LISTAR_CORREOS_CONTINGENCIA.
-- Normales y de lote: registradas desde pInDesde (YYYY-MM-DD HH24:MI:SS).
-- Si pInDesde es NULL solo se listan las de contingencia.
-- Las de lote entran solo con pInIncluirLote = 1 y van despues de las individuales.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_LISTAR_CORREOS_WEB (
    pInDesde        IN VARCHAR2,
    pInIncluirLote  IN NUMBER,
    pInCantidad     IN NUMBER,
    pOutDatos       OUT SYS_REFCURSOR,
    pOutCodError    OUT VARCHAR2,
    pOutDesError    OUT VARCHAR2
) AS
    lExcError       EXCEPTION;
    lDatDesde       DATE;
    lDatDia         DATE;
    lStrHora        VARCHAR2(8);
    lIntLote        NUMBER(1);
    lIntCantidad    NUMBER(5);
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := NULL;
    lDatDesde    := NULL;
    lDatDia      := NULL;
    lStrHora     := '00:00:00';
    lIntLote     := CASE WHEN pInIncluirLote = 1 THEN 1 ELSE 0 END;
    lIntCantidad := LEAST(GREATEST(NVL(pInCantidad, 50), 1), 1000);

    IF pInDesde IS NOT NULL AND TRIM(pInDesde) IS NOT NULL THEN
        BEGIN
            lDatDesde := TO_DATE(TRIM(pInDesde), 'YYYY-MM-DD HH24:MI:SS');
        EXCEPTION
            WHEN OTHERS THEN
                pOutCodError := 'WEB050';
                pOutDesError := 'La fecha desde del correo debe tener el formato AAAA-MM-DD HH24:MI:SS';
                RAISE lExcError;
        END;
        lDatDia  := TRUNC(lDatDesde);
        lStrHora := TO_CHAR(lDatDesde, 'HH24:MI:SS');
    END IF;

    OPEN pOutDatos FOR
        SELECT IDENTIFICADOR, ORIGEN, ID_DOC_FISCAL_FEEL
          FROM (
                SELECT c.IDENTIFICADOR,
                       'CI' AS ORIGEN,
                       c.ID_DOC_FISCAL_FEEL,
                       CASE WHEN c.ES_LOTE = 1 AND NVL(c.CONTINGENCIA, 0) = 0 THEN 1 ELSE 0 END AS PRIORIDAD,
                       CAST(c.FECHA_CREACION AS DATE) AS FECHA
                  FROM GANADERO.CI_FACTURA_COMPLEMENTO c
                  JOIN FACTURACION.F_DOC_FISCAL f
                    ON f.ID_DOC_FISCAL = c.ID_DOC_FISCAL_FEEL
                 WHERE c.USUARIO = 'web'
                   AND c.TZ_LOCK = 0
                   AND c.CANT_ENVIO_CORREO = 0
                   AND c.ID_DOC_FISCAL_FEEL > 0
                   AND TRIM(c.CUF) IS NOT NULL
                   AND TRIM(c.EMAIL) IS NOT NULL
                   AND NVL(c.COD_ESTADO_FACTURA, 'P') <> 'A'
                   AND TRIM(TO_CHAR(f.ESTADO_SIN)) = '908'
                   AND (
                        c.CONTINGENCIA = 1
                        OR (
                            lDatDia IS NOT NULL
                            AND c.COD_ESTADO_SOLICITUD IN ('E', 'F')
                            AND (NVL(c.ES_LOTE, 0) = 0 OR lIntLote = 1)
                            AND c.FECHA_CREACION >= lDatDia
                            AND (c.FECHA_CREACION >= lDatDia + 1
                                 OR NVL(TO_CHAR(c.HORA_CREACION), '00:00:00') >= lStrHora)
                        )
                   )
                UNION ALL
                SELECT m.IDENTIFICADOR,
                       'DFT' AS ORIGEN,
                       m.ID_DOC_FISCAL_FEEL,
                       CASE WHEN m.ES_LOTE = 1 AND NVL(m.CONTINGENCIA, 0) = 0 THEN 1 ELSE 0 END AS PRIORIDAD,
                       CAST(m.FECHA_PROCESO_ASIENTO AS DATE) AS FECHA
                  FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
                  JOIN FACTURACION.F_DOC_FISCAL f
                    ON f.ID_DOC_FISCAL = m.ID_DOC_FISCAL_FEEL
                 WHERE m.COD_MODULO_ORIGEN = 'WEB'
                   AND m.TZ_LOCK = 0
                   AND m.CANT_ENVIO_CORREO = 0
                   AND m.ID_DOC_FISCAL_FEEL > 0
                   AND TRIM(m.CUF_FEEL) IS NOT NULL
                   AND TRIM(m.EMAIL) IS NOT NULL
                   AND NVL(m.COD_ESTADO_FACTURA, 'P') <> 'A'
                   AND TRIM(TO_CHAR(f.ESTADO_SIN)) = '908'
                   AND (
                        m.CONTINGENCIA = 1
                        OR (
                            lDatDia IS NOT NULL
                            AND m.COD_ESTADO_SOLICITUD IN ('E', 'F')
                            AND (NVL(m.ES_LOTE, 0) = 0 OR lIntLote = 1)
                            AND EXISTS (
                                SELECT 1
                                  FROM GANADERO.DFT_SOLICITUDES_ENVIO s
                                 WHERE s.COD_MAESTRO_COMPLEMENTO = m.IDENTIFICADOR
                                   AND s.TZ_LOCK = 0
                                   AND s.FECHA_CREACION >= lDatDia
                                   AND (s.FECHA_CREACION >= lDatDia + 1
                                        OR NVL(TO_CHAR(s.HORA_CREACION), '00:00:00') >= lStrHora)
                            )
                        )
                   )
               )
         ORDER BY PRIORIDAD, FECHA, IDENTIFICADOR
         FETCH FIRST lIntCantidad ROWS ONLY;
EXCEPTION
    WHEN lExcError THEN
        OPEN pOutDatos FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS IDENTIFICADOR FROM DUAL WHERE 1 = 0;
END SPR_LISTAR_CORREOS_WEB;
/
