package com.bga.facturacion_services.facturacion.infrastructure.rest;

import java.util.List;

public record PaginaEventosFeel(
        List<EventoFeelResponse> eventos,
        int pagina,
        int tamano,
        int total) {
}
