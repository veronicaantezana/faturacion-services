-- Lee solo ESTADO_SIN de FACTURACION.F_DOC_FISCAL para el correo del canal web.
-- El texto de F_DOC_FISCAL_MENSAJE no cambia el envio: se muestra en el menu del historial.
-- Conexion GANADERO. Selecciona el CREATE OR REPLACE, sin la linea /, y Ctrl+Enter.
-- No se pega dentro de PKG_REGISTRO ni de PKG_CI_FACTURA.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_OBTENER_ESTADO_SIN_WEB (
    pInIdDocFiscal IN NUMBER,
    pInIdExterno   IN VARCHAR2,
    pOutEstadoSin  OUT VARCHAR2,
    pOutCodError   OUT VARCHAR2,
    pOutDesError   OUT VARCHAR2
) AS
    lStrEstado VARCHAR2(20);
BEGIN
    pOutCodError := 'COD000';
    pOutDesError := 'OK';
    pOutEstadoSin := NULL;

    IF pInIdDocFiscal IS NOT NULL AND pInIdDocFiscal > 0 THEN
        BEGIN
            SELECT TRIM(TO_CHAR(f.ESTADO_SIN))
              INTO lStrEstado
              FROM FACTURACION.F_DOC_FISCAL f
             WHERE f.ID_DOC_FISCAL = pInIdDocFiscal;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                lStrEstado := NULL;
        END;
    ELSIF pInIdExterno IS NOT NULL AND TRIM(pInIdExterno) IS NOT NULL THEN
        BEGIN
            SELECT TRIM(TO_CHAR(f.ESTADO_SIN))
              INTO lStrEstado
              FROM FACTURACION.F_DOC_FISCAL f
             WHERE f.ID_EXTERNO = TRIM(pInIdExterno);
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                lStrEstado := NULL;
            WHEN TOO_MANY_ROWS THEN
                lStrEstado := NULL;
        END;
    END IF;

    pOutEstadoSin := lStrEstado;
EXCEPTION
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        pOutEstadoSin := NULL;
END SPR_OBTENER_ESTADO_SIN_WEB;
/
