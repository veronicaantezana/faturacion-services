package com.bga.facturacion_services.facturacion.application;

import java.time.LocalDateTime;
import java.util.List;

/** Marca en el libro que el correo ya se publico en Kafka. */
public interface MarcaCorreoEnviado {
    void marcar(long identificador, String origen);

    /** Facturas del canal web con 908 y sin correo. Sin fecha desde, solo las de contingencia. */
    List<Pendiente> pendientes(LocalDateTime desde, boolean incluirLote, int cantidad);

    /** Toma el correo antes de publicarlo. Devuelve false si otra instancia ya lo tomo. */
    boolean reservar(long identificador, String origen);

    /** Deshace la reserva cuando el correo no se pudo publicar. */
    void liberar(long identificador, String origen);

    record Pendiente(long identificador, String origen, String idDocFiscalFeel) {}
}
