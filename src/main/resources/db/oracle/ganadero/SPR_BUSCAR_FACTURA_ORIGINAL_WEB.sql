-- Busca la factura web que se va a ajustar, por numero SIN y CUF.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_BUSCAR_FACTURA_ORIGINAL_WEB (
    pInNumero         IN NUMBER,
    pInCuf            IN VARCHAR2,
    pOutIdentificador OUT NUMBER,
    pOutCodError      OUT VARCHAR2,
    pOutDesError      OUT VARCHAR2
) AS
    lIntCi  NUMBER(5);
    lIntDft NUMBER(5);
    lStrCuf VARCHAR2(200);
BEGIN
    pOutIdentificador := NULL;
    IF pInNumero IS NULL OR pInNumero <= 0 OR pInCuf IS NULL OR TRIM(pInCuf) IS NULL THEN
        pOutCodError := 'WEB023';
        pOutDesError := 'Falta el numero o el CUF de la factura original';
        RETURN;
    END IF;

    lStrCuf := TRIM(pInCuf);

    SELECT COUNT(*)
      INTO lIntCi
      FROM GANADERO.CI_FACTURA_COMPLEMENTO
     WHERE NRO_FACTURA_SIN = pInNumero
       AND TRIM(CUF) = lStrCuf
       AND USUARIO = 'web'
       AND TZ_LOCK = 0;

    SELECT COUNT(*)
      INTO lIntDft
      FROM GANADERO.DFT_MAESTRO_COMPLEMENTO
     WHERE NRO_FACTURA_SIN_FEEL = pInNumero
       AND TRIM(CUF_FEEL) = lStrCuf
       AND COD_MODULO_ORIGEN = 'WEB'
       AND TZ_LOCK = 0;

    IF lIntCi + lIntDft = 0 THEN
        pOutCodError := 'WEB024';
        pOutDesError := 'No hay una factura de este canal con ese numero y ese CUF';
        RETURN;
    END IF;
    IF lIntCi + lIntDft > 1 THEN
        pOutCodError := 'WEB025';
        pOutDesError := 'Hay mas de una factura con ese numero y ese CUF';
        RETURN;
    END IF;

    IF lIntCi = 1 THEN
        SELECT IDENTIFICADOR
          INTO pOutIdentificador
          FROM GANADERO.CI_FACTURA_COMPLEMENTO
         WHERE NRO_FACTURA_SIN = pInNumero
           AND TRIM(CUF) = lStrCuf
           AND USUARIO = 'web'
           AND TZ_LOCK = 0;
    ELSE
        SELECT IDENTIFICADOR
          INTO pOutIdentificador
          FROM GANADERO.DFT_MAESTRO_COMPLEMENTO
         WHERE NRO_FACTURA_SIN_FEEL = pInNumero
           AND TRIM(CUF_FEEL) = lStrCuf
           AND COD_MODULO_ORIGEN = 'WEB'
           AND TZ_LOCK = 0;
    END IF;

    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN OTHERS THEN
        pOutIdentificador := NULL;
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
END SPR_BUSCAR_FACTURA_ORIGINAL_WEB;
/
