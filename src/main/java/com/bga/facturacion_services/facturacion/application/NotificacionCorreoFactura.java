package com.bga.facturacion_services.facturacion.application;

/** Aviso al cliente cuando la factura queda emitida, anulada o con la anulación revertida. */
public interface NotificacionCorreoFactura {
    void facturaEmitida(RegistroFactura registro);

    void facturaAnulada(RegistroFactura registro);

    void facturaRevertida(RegistroFactura registro);

    /** Un correo, el que corresponde al estado SIN actual. Cada llamada publica uno. */
    void reenviar(RegistroFactura registro);
}
