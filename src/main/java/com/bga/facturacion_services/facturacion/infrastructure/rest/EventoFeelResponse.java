package com.bga.facturacion_services.facturacion.infrastructure.rest;

/** Fila de FACTURACION.F_EVENTO. El evento se crea en la pantalla de FEEL. */
public record EventoFeelResponse(
        long idEvento,
        Integer tipo,
        String inicio,
        String fin,
        String referencia,
        String estado,
        String usuario,
        String actualizacion) {
}
