-- Alta del sector educativo que sale por facturacion a terceros.
-- Procedimiento suelto del esquema GANADERO. En DBeaver queda en Procedimientos,
-- al mismo nivel que PKG_DFT_FACTURACION_TERCEROS. No se pega dentro del paquete:
-- escribe las tablas que ese paquete ya lee.
-- Antes de ejecutar el script, cambia el delimitador del editor de ; a /.
-- No hace COMMIT. Lo confirma Java.

CREATE OR REPLACE PROCEDURE GANADERO.SPR_REGISTRAR_FACTURA_TERCEROS (
    pInNitEmisor                 IN NUMBER,
    pInRazonSocialEmisor         IN VARCHAR2,
    pInCodDocumentoSector        IN NUMBER,
    pInCodTipoFactura            IN NUMBER,
    pInSucursalSin               IN NUMBER,
    pInCodPuntoVenta             IN NUMBER,
    pInMunicipioSin              IN VARCHAR2,
    pInTelefono                  IN VARCHAR2,
    pInRazonSocialCliente        IN VARCHAR2,
    pInCodTipoDocumentoIdentidad IN VARCHAR2,
    pInNumeroDocumento           IN VARCHAR2,
    pInComplemento               IN VARCHAR2,
    pInCodCliente                IN VARCHAR2,
    pInNombreDeudor              IN VARCHAR2,
    pInPeriodoFacturado          IN VARCHAR2,
    pInEmail                     IN VARCHAR2,
    pInCodMetodoPago             IN VARCHAR2,
    pInNumeroTarjeta             IN NUMBER,
    pInCodMoneda                 IN VARCHAR2,
    pInTipoCambio                IN NUMBER,
    pInMontoDescuento            IN NUMBER,
    pInMontoTotal                IN NUMBER,
    pInMontoTotalMoneda          IN NUMBER,
    pInMontoTotalSujetoIva       IN NUMBER,
    pInCodExcepcion              IN NUMBER,
    pInCafc                      IN VARCHAR2,
    pInDetalleJson               IN CLOB,
    pInCodSistemaOrigen          IN VARCHAR2,
    pInUsuario                   IN VARCHAR2,
    pInEstadoEnvio               IN VARCHAR2,
    pInContingencia              IN NUMBER,
    pInCodEvento                 IN NUMBER,
    pInFechaEmision              IN VARCHAR2,
    pInEsLote                    IN NUMBER,
    pInNroLote                   IN NUMBER,
    pInUltFacturaLote            IN NUMBER,
    pOutIdMaestro                OUT NUMBER,
    pOutNroSolicitud             OUT NUMBER,
    pOutCodError                 OUT VARCHAR2,
    pOutDesError                 OUT VARCHAR2
) AS
    lExcError           EXCEPTION;
    lIntCantidadDetalle NUMBER(5);
    lIntIdMaestro       NUMBER(16);
    lIntNroSolicitud    NUMBER(16);
    lStrCodError        VARCHAR2(20);
    lStrMensaje         VARCHAR2(500);
    lStrEstadoEnvio     VARCHAR2(1);
    lIntContingencia    NUMBER(1);
    lIntCodEvento       NUMBER(16);
    lDatFechaEmision    DATE;
    lIntEsLote          NUMBER(1);
    lIntNroLote         NUMBER(16);
    lIntUltFacturaLote  NUMBER(1);
BEGIN
    /*========================================================================================
        Autor      : Ruth Veronica Antezana Espinoza
        Fecha      : 01/12/2026
        Descripcion: Alta de factura sector educativo recibida desde Angular.
                     Inserta DFT_MAESTRO_COMPLEMENTO, DFT_DETALLE_COMPLEMENTO
                     y DFT_SOLICITUDES_ENVIO. El envio individual nace en P.
                     El envio por paquete de contingencia nace en C.
                     El envio por lote masivo nace en M.
                     El id que viaja a FEEL es T- mas el identificador del maestro.
        Referencia : PKG_DFT_FACTURACION_TERCEROS
        ========================================================================================
    */
    lStrCodError := 'COD000';
    lStrMensaje  := NULL;
    lStrEstadoEnvio  := NVL(TRIM(pInEstadoEnvio), 'P');
    lIntContingencia := NVL(pInContingencia, 0);
    lIntCodEvento    := NVL(pInCodEvento, 0);
    lDatFechaEmision := NULL;
    IF pInFechaEmision IS NOT NULL AND TRIM(pInFechaEmision) IS NOT NULL THEN
        lDatFechaEmision := TO_DATE(SUBSTR(TRIM(pInFechaEmision), 1, 19), 'YYYY-MM-DD HH24:MI:SS');
    END IF;

    lIntEsLote         := NVL(pInEsLote, 0);
    lIntNroLote        := NVL(pInNroLote, 0);
    lIntUltFacturaLote := NVL(pInUltFacturaLote, 0);

    IF lStrEstadoEnvio NOT IN ('P', 'C', 'M') THEN
        lStrCodError := 'TER005';
        lStrMensaje  := 'El estado de envio solo puede ser P, C o M';
        RAISE lExcError;
    END IF;

    IF lStrEstadoEnvio = 'C' AND (lIntContingencia <> 1 OR lIntCodEvento <= 0 OR lDatFechaEmision IS NULL) THEN
        lStrCodError := 'TER006';
        lStrMensaje  := 'El envio por paquete exige contingencia, evento y fecha';
        RAISE lExcError;
    END IF;

    IF lStrEstadoEnvio = 'M' AND (lIntEsLote <> 1 OR lIntContingencia = 1) THEN
        lStrCodError := 'TER007';
        lStrMensaje  := 'El envio por lote exige ES_LOTE y no admite contingencia';
        RAISE lExcError;
    END IF;

    IF pInNitEmisor IS NULL
       OR pInRazonSocialEmisor IS NULL
       OR pInCodDocumentoSector IS NULL
       OR pInRazonSocialCliente IS NULL
       OR pInNumeroDocumento IS NULL
       OR pInCodMetodoPago IS NULL
       OR pInMontoTotal IS NULL
       OR pInDetalleJson IS NULL
       OR pInCodSistemaOrigen IS NULL
       OR pInUsuario IS NULL
       OR pInPeriodoFacturado IS NULL THEN
        lStrCodError := 'TER001';
        lStrMensaje  := 'Faltan datos obligatorios de la cabecera';
        RAISE lExcError;
    END IF;

    IF pInCodDocumentoSector <> 11 THEN
        lStrCodError := 'TER002';
        lStrMensaje  := 'Esta alta solo recibe el sector educativo';
        RAISE lExcError;
    END IF;

    IF pInMontoTotal <= 0 THEN
        lStrCodError := 'TER003';
        lStrMensaje  := 'El monto total debe ser mayor a cero';
        RAISE lExcError;
    END IF;

    SELECT COUNT(*)
      INTO lIntCantidadDetalle
      FROM JSON_TABLE(pInDetalleJson, '$[*]'
             COLUMNS (descripcion VARCHAR2(500) PATH '$.descripcion')) jt;

    IF lIntCantidadDetalle <= 0 THEN
        lStrCodError := 'TER004';
        lStrMensaje  := 'La factura no tiene detalle';
        RAISE lExcError;
    END IF;

    lIntIdMaestro    := GANADERO.SEQ_DFT_MAESTRO_COMPLEMENTO.NEXTVAL;
    lIntNroSolicitud := GANADERO.SEQ_DFT_SOLICITUDES_ENVIO.NEXTVAL;

    INSERT INTO GANADERO.DFT_MAESTRO_COMPLEMENTO (
           IDENTIFICADOR, ASIENTO, SUCURSAL_ASIENTO, COD_SUCURSAL_CONTA, FECHA_PROCESO_ASIENTO,
           COD_EMPRESA_EXTERNA, COD_CLIENTE, NOMBRE_DEUDOR, RAZON_SOCIAL_CLIENTE,
           COD_TIPO_DOCUMENTO_IDENTIDAD, COMPLEMENTO, EMAIL, TELEFONO, COD_EXCEPCION,
           DESC_MONEDA, PERIODO_FACTURADO, COD_MONEDA, TIPO_CAMBIO, MONTO_DESCUENTO,
           MONTO_TOTAL_MONEDA, MONTO_TOTAL, MONTO_TOTAL_SUJETO_IVA, PAIS, DESC_SUCURSAL,
           NIT_EMISOR, RAZON_SOCIAL_EMISOR, COD_CANAL, COD_PUNTO_VENTA, COD_METODO_PAGO,
           NUMERO_TARJETA, COD_DOCUMENTO_SECTOR, COD_SISTEMA_ORIGEN, COD_TIPO_FACTURA,
           COD_EVENTO_SIGNIF, COD_CAFC, CONTINGENCIA, ES_LOTE, NRO_LOTE, ULT_FACTURA_LOTE,
           ID_DOC_FISCAL_FEEL, NRO_FACTURA_SIN_FEEL, FECHA_EMISION_FEEL, FECHA_EMISION_SIN_FEEL,
           CUF_FEEL, CUFD_FEEL, LEYENDA_FEEL, DIRECCION_SUCURSAL_SIN_FEEL, SUCURSAL_SIN,
           MUNICIPIO_SIN, COD_ESTADO_SOLICITUD, COD_ESTADO_FACTURA, COD_ESTADO_OBSERVACION_SIN,
           COD_MOTIVO_ANULACION, COD_ACT_ECONOMICA, FACTURA_XML_FIRMADO, USUARIO,
           COD_MODULO_ORIGEN, TZ_LOCK, COD_SOLICITANTE, NUMERO_DOCUMENTO
    ) VALUES (
           lIntIdMaestro, lIntIdMaestro, 0, NVL(pInSucursalSin, 0), TRUNC(SYSDATE),
           0, pInCodCliente, pInNombreDeudor, pInRazonSocialCliente,
           pInCodTipoDocumentoIdentidad, pInComplemento, pInEmail, pInTelefono, NVL(pInCodExcepcion, 0),
           NULL, pInPeriodoFacturado, pInCodMoneda, NVL(pInTipoCambio, 1), NVL(pInMontoDescuento, 0),
           NVL(pInMontoTotalMoneda, pInMontoTotal), pInMontoTotal, NVL(pInMontoTotalSujetoIva, pInMontoTotal),
           'BOLIVIA', 'BOLIVIA',
           pInNitEmisor, pInRazonSocialEmisor, 0, NVL(pInCodPuntoVenta, 0), pInCodMetodoPago,
           NVL(pInNumeroTarjeta, 0), pInCodDocumentoSector, pInCodSistemaOrigen, NVL(pInCodTipoFactura, 1),
           lIntCodEvento, pInCafc, lIntContingencia, lIntEsLote, lIntNroLote, lIntUltFacturaLote,
           NULL, NULL, lDatFechaEmision, NULL,
           NULL, NULL, NULL, NULL, NVL(pInSucursalSin, 0),
           pInMunicipioSin, lStrEstadoEnvio, 'P', NULL,
           NULL, NULL, NULL, pInUsuario,
           'WEB', 0, NULL, pInNumeroDocumento
    );

    INSERT INTO GANADERO.DFT_DETALLE_COMPLEMENTO (
           IDENTIFICADOR, COD_MAESTRO_COMPLEMENTO, COD_ACT_ECONOMICA, COD_PRODUCTO_SIN,
           COD_PRODUCTO, DESCRIPCION, COD_UNIDAD_MEDIDA, DESC_UNIDAD_MEDIDA,
           CANTIDAD, PRECIO_UNITARIO, MONTO_DESCUENTO, MONTO_FACTURABLE, TZ_LOCK
    )
    SELECT GANADERO.SEQ_DFT_DETALLE_COMPLEMENTO.NEXTVAL,
           lIntIdMaestro,
           jt.actividad_economica,
           jt.codigo_producto_sin,
           NVL(jt.codigo_producto, jt.codigo_producto_sin),
           jt.descripcion,
           jt.unidad_medida,
           NVL((SELECT fp.DESCRIPTION
                  FROM FACTURACION.F_PARAM fp
                 WHERE fp.PARAM_TBZ = 'UNIDAD_MEDIDA'
                   AND fp.PARAM_VALUE = TO_CHAR(jt.unidad_medida)
                   AND ROWNUM = 1), TO_CHAR(jt.unidad_medida)),
           jt.cantidad,
           jt.precio_unitario,
           NVL(jt.monto_descuento, 0),
           jt.subtotal,
           0
      FROM JSON_TABLE(pInDetalleJson, '$[*]'
             COLUMNS (
                 actividad_economica VARCHAR2(30)  PATH '$.actividadEconomica',
                 codigo_producto_sin VARCHAR2(30)  PATH '$.codigoProductoSin',
                 codigo_producto     VARCHAR2(50)  PATH '$.codigoProducto',
                 descripcion         VARCHAR2(500) PATH '$.descripcion',
                 cantidad            NUMBER        PATH '$.cantidad',
                 unidad_medida       NUMBER        PATH '$.unidadMedida',
                 precio_unitario     NUMBER        PATH '$.precioUnitario',
                 monto_descuento     NUMBER        PATH '$.montoDescuento',
                 subtotal            NUMBER        PATH '$.subTotal'
             )) jt;

    INSERT INTO GANADERO.DFT_SOLICITUDES_ENVIO (
           IDENTIFICADOR, COD_ERROR, COD_ESTADO, FECHA_CREACION, HORA_CREACION,
           TZ_LOCK, COD_SOLICITUDES_CONFIRMACION, COD_MAESTRO_COMPLEMENTO,
           JSON_DATO_ENVIO, JSON_DATO_RESPUESTA
    ) VALUES (
           lIntNroSolicitud, NULL, lStrEstadoEnvio, TRUNC(SYSDATE), TO_CHAR(SYSDATE, 'HH24:MI:SS'),
           0, 0, lIntIdMaestro,
           NULL, NULL
    );

    pOutIdMaestro    := lIntIdMaestro;
    pOutNroSolicitud := lIntNroSolicitud;
    pOutCodError     := lStrCodError;
    pOutDesError     := NULL;

EXCEPTION
    WHEN lExcError THEN
        pOutIdMaestro    := NULL;
        pOutNroSolicitud := NULL;
        pOutCodError     := lStrCodError;
        pOutDesError     := lStrMensaje;
    WHEN OTHERS THEN
        pOutIdMaestro    := NULL;
        pOutNroSolicitud := NULL;
        pOutCodError     := TO_CHAR(SQLCODE);
        pOutDesError     := SQLERRM;
END SPR_REGISTRAR_FACTURA_TERCEROS;
/
