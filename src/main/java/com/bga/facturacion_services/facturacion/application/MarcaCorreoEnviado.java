package com.bga.facturacion_services.facturacion.application;

import java.util.List;

/** Marca en el libro que el correo ya se publico en Kafka. */
public interface MarcaCorreoEnviado {
    void marcar(long identificador, String origen);

    List<Pendiente> pendientesContingencia();

    record Pendiente(long identificador, String origen) {}
}
