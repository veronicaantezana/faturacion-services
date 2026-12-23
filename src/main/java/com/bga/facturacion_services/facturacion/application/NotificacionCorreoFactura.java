package com.bga.facturacion_services.facturacion.application;

/** Aviso al cliente cuando la factura queda emitida, anulada o con la anulación revertida. */
public interface NotificacionCorreoFactura {
    boolean facturaEmitida(RegistroFactura registro);

    boolean facturaAnulada(RegistroFactura registro);

    boolean facturaRevertida(RegistroFactura registro);

    /** Un correo, el que corresponde al estado SIN actual. Cada llamada publica uno. */
    boolean reenviar(RegistroFactura registro);
}
