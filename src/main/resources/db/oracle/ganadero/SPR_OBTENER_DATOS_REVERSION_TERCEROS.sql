-- Datos para revertir la anulacion del sector educativo. No cambia la fila.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_OBTENER_DATOS_REVERSION_TERCEROS (
    pInIdMaestro IN NUMBER,
    pOutDatos    OUT SYS_REFCURSOR,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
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
      FROM GANADERO.DFT_MAESTRO_COMPLEMENTO
     WHERE IDENTIFICADOR = pInIdMaestro
       AND COD_MODULO_ORIGEN = 'WEB'
       AND TZ_LOCK = 0;

    IF lIntExiste <> 1 THEN
        pOutCodError := 'TER040';
        pOutDesError := 'No esta la factura de terceros para revertir la anulacion';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    SELECT m.COD_DOCUMENTO_SECTOR,
           NVL(m.COD_ESTADO_FACTURA, 'P'),
           NVL(m.COD_MOTIVO_ANULACION, 0),
           NVL(TRUNC(m.FECHA_EMISION_FEEL), TRUNC(m.FECHA_PROCESO_ASIENTO))
      INTO lIntSector, lStrEstado, lIntMotivo, lDatEmision
      FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
     WHERE m.IDENTIFICADOR = pInIdMaestro
       AND m.COD_MODULO_ORIGEN = 'WEB'
       AND m.TZ_LOCK = 0;

    IF lIntSector <> 11 THEN
        pOutCodError := 'TER041';
        pOutDesError := 'Esta reversion solo recibe el sector educativo';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    IF lStrEstado <> 'A' OR lIntMotivo = 0 THEN
        pOutCodError := 'TER042';
        pOutDesError := 'La factura no esta anulada. No se puede revertir.';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    IF lDatEmision IS NULL THEN
        pOutCodError := 'TER043';
        pOutDesError := 'La factura no tiene fecha de emision para calcular el plazo de reversion';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    lDatLimite := TO_DATE('09' || TO_CHAR(ADD_MONTHS(lDatEmision, 1), 'MMYYYY'), 'DDMMYYYY');
    IF TRUNC(SYSDATE) > lDatLimite THEN
        pOutCodError := 'TER044';
        pOutDesError := 'Paso el dia 9 del mes siguiente a la emision. Ya no se puede revertir la anulacion.';
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
        RETURN;
    END IF;

    OPEN pOutDatos FOR
        SELECT m.NIT_EMISOR, m.CUF_FEEL AS CUF, m.USUARIO
          FROM GANADERO.DFT_MAESTRO_COMPLEMENTO m
         WHERE m.IDENTIFICADOR = pInIdMaestro
           AND m.COD_MODULO_ORIGEN = 'WEB'
           AND m.TZ_LOCK = 0;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        OPEN pOutDatos FOR SELECT NULL AS NIT_EMISOR FROM DUAL WHERE 1 = 0;
END SPR_OBTENER_DATOS_REVERSION_TERCEROS;
/
