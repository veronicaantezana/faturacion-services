package com.bga.facturacion_services.facturacion.infrastructure.rest;

import java.math.BigDecimal;

/** Fila del historial web leida de CI_FACTURA_COMPLEMENTO. */
public record FacturaWebResponse(
        long identificador,
        Long numeroFacturaSin,
        String fechaEmision,
        String nitEmisor,
        String razonSocialEmisor,
        String nombreRazonSocial,
        String numeroDocumento,
        String complemento,
        int codigoDocumentoSector,
        BigDecimal montoTotal,
        String cuf,
        String estadoSolicitud,
        Integer codigoSucursal,
        Integer codigoPuntoVenta,
        Integer codigoMetodoPago,
        Integer codigoTipoDocumentoIdentidad,
        String correoCliente,
        String origen,
        String estadoObservacionSin,
        String descripcionEstadoSin,
        String estadoFactura,
        Integer codigoMotivoAnulacion,
        Integer contingencia) {

    public FacturaWebResponse conEstadoFactura(String estado) {
        return new FacturaWebResponse(identificador, numeroFacturaSin, fechaEmision, nitEmisor, razonSocialEmisor,
                nombreRazonSocial, numeroDocumento, complemento, codigoDocumentoSector, montoTotal, cuf,
                estadoSolicitud, codigoSucursal, codigoPuntoVenta, codigoMetodoPago, codigoTipoDocumentoIdentidad,
                correoCliente, origen, estadoObservacionSin, descripcionEstadoSin, estado, codigoMotivoAnulacion,
                contingencia);
    }
}
