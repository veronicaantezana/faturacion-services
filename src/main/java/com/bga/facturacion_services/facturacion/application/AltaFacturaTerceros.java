package com.bga.facturacion_services.facturacion.application;

import com.bga.facturacion_services.facturacion.domain.Factura;

/** Alta del sector educativo en las tablas DFT. Sin URL de Oracle no hace nada. */
public interface AltaFacturaTerceros {
    Resultado registrar(Factura factura);

    default void guardarRespuestaFeel(Resultado alta, ResultadoEmision emision) {}

    default void guardarJsonPaquete(Resultado alta, String jsonEnvio) {}

    record Resultado(long idMaestro, long nroSolicitud) {}

    class Rechazo extends RuntimeException {
        public Rechazo(String mensaje) { super(mensaje); }
    }
}
