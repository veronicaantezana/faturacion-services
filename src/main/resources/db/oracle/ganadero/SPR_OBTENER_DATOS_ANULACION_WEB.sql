-- Datos para anular una factura web. No cambia la fila.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_OBTENER_DATOS_ANULACION_WEB (
    pInIdComplemento IN NUMBER,
    pOutDatos        OUT SYS_REFCURSOR,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lIntExiste   NUMBER(5);
    lIntSector   NUMBER(3);
    lIntIdFeel   NUMBER(15);
    lIntRechazo  NUMBER(5);
    lStrEstadoSin VARCHAR2(10);
    lStrDescFeel  VARCHAR2(500);
    lStrMensajeSin VARCHAR2(500);
    lStrIdErp    VARCHAR2(30);
    lDatEmision  DATE;
    lDatLimite   DATE;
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

    SELECT c.COD_DOCUMENTO_SECTOR,
           NVL(TRUNC(c.FECHA_EMISION), TRUNC(c.FECHA_CREACION))
      INTO lIntSector, lDatEmision
      FROM GANADERO.CI_FACTURA_COMPLEMENTO c
     WHERE c.IDENTIFICADOR = pInIdComplemento
       AND c.USUARIO = 'web'
       AND c.TZ_LOCK = 0;

    IF lDatEmision IS NULL THEN
        pOutCodError := 'WEB033';
        pOutDesError := 'La factura no tiene fecha de emision para calcular el plazo de anulacion';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    -- Ultimo dia admitido: el 9 del mes siguiente a la emision. Ese dia todavia se puede anular.
    lDatLimite := TO_DATE('09' || TO_CHAR(ADD_MONTHS(lDatEmision, 1), 'MMYYYY'), 'DDMMYYYY');
    IF TRUNC(SYSDATE) > lDatLimite THEN
        pOutCodError := 'WEB034';
        IF lIntSector = 24 THEN
            pOutDesError := 'Paso el dia 9 del mes siguiente a la emision. Esta nota ya no se puede anular.';
        ELSE
            pOutDesError := 'Paso el dia 9 del mes siguiente a la emision. Ya no se puede anular; corresponde emitir una nota de credito-debito.';
        END IF;
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    -- 902 es el rechazo del SIN. Una factura rechazada no se anula.
    lIntIdFeel := 0;
    lStrEstadoSin := NULL;
    SELECT NVL(c.ID_DOC_FISCAL_FEEL, 0)
      INTO lIntIdFeel
      FROM GANADERO.CI_FACTURA_COMPLEMENTO c
     WHERE c.IDENTIFICADOR = pInIdComplemento
       AND c.USUARIO = 'web'
       AND c.TZ_LOCK = 0;

    IF lIntIdFeel > 0 THEN
        BEGIN
            SELECT TO_CHAR(f.ESTADO_SIN), f.CODIGO_DESCRIPCION
              INTO lStrEstadoSin, lStrDescFeel
              FROM FACTURACION.F_DOC_FISCAL f
             WHERE f.ID_DOC_FISCAL = lIntIdFeel;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                lStrEstadoSin := NULL;
        END;
    END IF;

    IF lStrEstadoSin IS NULL THEN
        BEGIN
            SELECT JSON_VALUE(s.JSON_DATO_ENVIO, '$.idDocFiscalERP' RETURNING VARCHAR2(30))
              INTO lStrIdErp
              FROM GANADERO.FAC_SOLICITUDES_ENVIO s
             WHERE s.COD_CI_FACTURA_COMPLEMENTO = pInIdComplemento
               AND s.TZ_LOCK = 0
             ORDER BY s.IDENTIFICADOR DESC
             FETCH FIRST 1 ROW ONLY;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                lStrIdErp := NULL;
        END;

        IF lStrIdErp IS NOT NULL THEN
            BEGIN
                SELECT f.ID_DOC_FISCAL, TO_CHAR(f.ESTADO_SIN), f.CODIGO_DESCRIPCION
                  INTO lIntIdFeel, lStrEstadoSin, lStrDescFeel
                  FROM FACTURACION.F_DOC_FISCAL f
                 WHERE f.ID_EXTERNO = lStrIdErp;
            EXCEPTION
                WHEN NO_DATA_FOUND THEN
                    lStrEstadoSin := NULL;
                WHEN TOO_MANY_ROWS THEN
                    lStrEstadoSin := NULL;
            END;
        END IF;
    END IF;

    -- El rechazo del SIN esta en Mensajes SIN, aunque ESTADO_SIN diga 908.
    IF lIntIdFeel > 0 THEN
        SELECT COUNT(*)
          INTO lIntRechazo
          FROM FACTURACION.F_DOC_FISCAL_MENSAJE m
         WHERE m.ID_DOC_FISCAL = lIntIdFeel
           AND (UPPER(m.DESCRIPCION) = 'RECHAZADA'
                OR UPPER(m.DESCRIPCION) LIKE '%NO TIENE HABILITADO EL DOCUMENTO SECTOR%');
        IF lIntRechazo > 0 THEN
            lStrEstadoSin := '902';
        END IF;
    END IF;

    IF lStrEstadoSin = '902' THEN
        lStrMensajeSin := NULL;
        IF lIntIdFeel > 0 THEN
            BEGIN
                SELECT LISTAGG(DESCRIPCION, '. ') WITHIN GROUP (ORDER BY DESCRIPCION)
                  INTO lStrMensajeSin
                  FROM FACTURACION.F_DOC_FISCAL_MENSAJE
                 WHERE ID_DOC_FISCAL = lIntIdFeel;
            EXCEPTION
                WHEN OTHERS THEN
                    lStrMensajeSin := NULL;
            END;
        END IF;

        UPDATE GANADERO.CI_FACTURA_COMPLEMENTO
           SET COD_ESTADO_SOLICITUD = 'O',
               COD_ESTADO_OBSERVACION_SIN = '902',
               FECHA_MODIFICACION = TRUNC(SYSDATE),
               HORA_MODIFICACION = TO_CHAR(SYSDATE, 'HH24:MI:SS')
         WHERE IDENTIFICADOR = pInIdComplemento
           AND USUARIO = 'web'
           AND TZ_LOCK = 0;

        pOutCodError := 'WEB035';
        pOutDesError := 'Codigo SIN ' || lStrEstadoSin
            || CASE WHEN lStrMensajeSin IS NOT NULL THEN ': ' || lStrMensajeSin ELSE '' END
            || '. No se puede anular.';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    -- 908 es Recepcion validada, el unico codigo del SIN con el que este canal llama a anularSync.
    IF lStrEstadoSin IS NULL OR lStrEstadoSin <> '908' THEN
        pOutCodError := 'WEB036';
        IF lStrEstadoSin IS NULL THEN
            pOutDesError := 'Se envio a FEEL, pero no hay codigo del SIN en esta base. No se puede anular.';
        ELSE
            pOutDesError := 'Codigo SIN ' || lStrEstadoSin || ': '
                || NVL(lStrDescFeel, 'sin descripcion en la respuesta guardada')
                || '. No se puede anular.';
        END IF;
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
