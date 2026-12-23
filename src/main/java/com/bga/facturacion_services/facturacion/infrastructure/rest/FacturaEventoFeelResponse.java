package com.bga.facturacion_services.facturacion.infrastructure.rest;

/** Factura del canal web asociada por FEEL a un evento de F_DOC_FISCAL. */
public record FacturaEventoFeelResponse(
        long identificador,
        Long numeroFacturaSin,
        Integer sucursal,
        String cliente,
        String montoTotal,
        String cuf,
        String estadoFeel,
        String estadoSin,
        Integer contingencia,
        String origen,
        String correo,
        Integer correosPublicados) {
}
