package com.bga.facturacion_services.facturacion.infrastructure.rest;

public record EstadoDocumentoFeelResponse(
        String codRespuesta,
        String txtRespuesta,
        String codEstado,
        String codigoRecepcion,
        boolean fueraLinea,
        String aviso) {
}
