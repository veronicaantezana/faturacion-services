-- Datos para revertir la anulacion de una factura web. No cambia la fila.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_OBTENER_DATOS_REVERSION_WEB (
    pInIdComplemento IN NUMBER,
    pOutDatos        OUT SYS_REFCURSOR,
    pOutCodError     OUT VARCHAR2,
    pOutDesError     OUT VARCHAR2
) AS
    lIntExiste  NUMBER(5);
    lIntSector  NUMBER(3);
    lIntMotivo  NUMBER(5);
    lStrEstado  VARCHAR2(2);
    lDatEmision DATE;
    lDatLimite  DATE;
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
        pOutCodError := 'WEB040';
        pOutDesError := 'No esta la factura web para revertir la anulacion';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    SELECT c.COD_DOCUMENTO_SECTOR,
           NVL(c.COD_ESTADO_FACTURA, 'P'),
           NVL(c.COD_MOTIVO_ANULACION, 0),
           NVL(TRUNC(c.FECHA_EMISION), TRUNC(c.FECHA_CREACION))
      INTO lIntSector, lStrEstado, lIntMotivo, lDatEmision
      FROM GANADERO.CI_FACTURA_COMPLEMENTO c
     WHERE c.IDENTIFICADOR = pInIdComplemento
       AND c.USUARIO = 'web'
       AND c.TZ_LOCK = 0;

    IF lIntSector NOT IN (1, 9, 15, 24) THEN
        pOutCodError := 'WEB041';
        pOutDesError := 'Esta reversion no recibe el sector ' || lIntSector;
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    IF lStrEstado <> 'A' OR lIntMotivo = 0 THEN
        pOutCodError := 'WEB042';
        pOutDesError := 'La factura no esta anulada. No se puede revertir.';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    IF lDatEmision IS NULL THEN
        pOutCodError := 'WEB043';
        pOutDesError := 'La factura no tiene fecha de emision para calcular el plazo de reversion';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    lDatLimite := TO_DATE('09' || TO_CHAR(ADD_MONTHS(lDatEmision, 1), 'MMYYYY'), 'DDMMYYYY');
    IF TRUNC(SYSDATE) > lDatLimite THEN
        pOutCodError := 'WEB044';
        pOutDesError := 'Paso el dia 9 del mes siguiente a la emision. Ya no se puede revertir la anulacion.';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    OPEN pOutDatos FOR
        SELECT c.NIT_EMISOR, c.CUF, c.USUARIO
          FROM GANADERO.CI_FACTURA_COMPLEMENTO c
         WHERE c.IDENTIFICADOR = pInIdComplemento
           AND c.USUARIO = 'web'
           AND c.TZ_LOCK = 0;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
END SPR_OBTENER_DATOS_REVERSION_WEB;
/
