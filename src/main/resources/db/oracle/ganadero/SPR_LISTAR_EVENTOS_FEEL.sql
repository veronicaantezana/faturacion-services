-- Eventos significativos que FEEL ya guardo en FACTURACION.F_EVENTO.
-- Conexion GANADERO. No crea el evento y no hace COMMIT.
-- Selecciona el bloque CREATE OR REPLACE, sin la linea /, y ejecuta con Ctrl+Enter.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_LISTAR_EVENTOS_FEEL (
    pInTexto     IN VARCHAR2,
    pInPagina    IN NUMBER,
    pInTamano    IN NUMBER,
    pOutDatos    OUT SYS_REFCURSOR,
    pOutTotal    OUT NUMBER,
    pOutCodError OUT VARCHAR2,
    pOutDesError OUT VARCHAR2
) AS
    lExcError EXCEPTION;
    lIntPagina NUMBER;
    lIntTamano NUMBER;
BEGIN
    lIntPagina := NVL(pInPagina, 1);
    lIntTamano := NVL(pInTamano, 10);
    IF lIntPagina < 1 THEN
        lIntPagina := 1;
    END IF;
    IF lIntTamano < 1 OR lIntTamano > 50 THEN
        lIntTamano := 10;
    END IF;

    SELECT COUNT(*)
      INTO pOutTotal
      FROM FACTURACION.F_EVENTO e
     WHERE pInTexto IS NULL
        OR TO_CHAR(e.ID_EVENTO) LIKE '%' || pInTexto || '%'
        OR TO_CHAR(e.TIPO) LIKE '%' || pInTexto || '%'
        OR UPPER(e.REFERENCIA) LIKE '%' || UPPER(pInTexto) || '%'
        OR UPPER(e.ESTADO) LIKE '%' || UPPER(pInTexto) || '%'
        OR TO_CHAR(e.INIT_STAMP, 'YYYY-MM-DD HH24:MI:SS') LIKE '%' || pInTexto || '%'
        OR TO_CHAR(e.END_STAMP, 'YYYY-MM-DD HH24:MI:SS') LIKE '%' || pInTexto || '%';

    OPEN pOutDatos FOR
        SELECT TO_CHAR(e.ID_EVENTO) AS ID_EVENTO,
               TO_CHAR(e.TIPO) AS TIPO,
               TO_CHAR(e.INIT_STAMP, 'YYYY-MM-DD HH24:MI:SS') AS INIT_STAMP,
               TO_CHAR(e.END_STAMP, 'YYYY-MM-DD HH24:MI:SS') AS END_STAMP,
               TO_CHAR(e.REFERENCIA) AS REFERENCIA,
               TO_CHAR(e.ESTADO) AS ESTADO,
               TO_CHAR(e.LAST_USER) AS LAST_USER,
               TO_CHAR(e.LAST_STAMP, 'YYYY-MM-DD HH24:MI:SS') AS LAST_STAMP
          FROM FACTURACION.F_EVENTO e
         WHERE pInTexto IS NULL
            OR TO_CHAR(e.ID_EVENTO) LIKE '%' || pInTexto || '%'
            OR TO_CHAR(e.TIPO) LIKE '%' || pInTexto || '%'
            OR UPPER(e.REFERENCIA) LIKE '%' || UPPER(pInTexto) || '%'
            OR UPPER(e.ESTADO) LIKE '%' || UPPER(pInTexto) || '%'
            OR TO_CHAR(e.INIT_STAMP, 'YYYY-MM-DD HH24:MI:SS') LIKE '%' || pInTexto || '%'
            OR TO_CHAR(e.END_STAMP, 'YYYY-MM-DD HH24:MI:SS') LIKE '%' || pInTexto || '%'
         ORDER BY e.ID_EVENTO DESC
        OFFSET (lIntPagina - 1) * lIntTamano ROWS
         FETCH NEXT lIntTamano ROWS ONLY;

    pOutCodError := 'COD000';
    pOutDesError := NULL;
EXCEPTION
    WHEN lExcError THEN
        pOutTotal := 0;
        OPEN pOutDatos FOR SELECT NULL AS ID_EVENTO FROM DUAL WHERE 1 = 0;
    WHEN OTHERS THEN
        pOutCodError := TO_CHAR(SQLCODE);
        pOutDesError := SQLERRM;
        pOutTotal := 0;
        OPEN pOutDatos FOR SELECT NULL AS ID_EVENTO FROM DUAL WHERE 1 = 0;
END SPR_LISTAR_EVENTOS_FEEL;
/
