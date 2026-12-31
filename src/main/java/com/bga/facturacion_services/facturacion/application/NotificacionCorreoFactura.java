package com.bga.facturacion_services.facturacion.application;

/** Aviso al cliente cuando la factura queda emitida, anulada o con la anulación revertida. */
public interface NotificacionCorreoFactura {
    /** Indica si el envio de correos esta habilitado y configurado. */
    boolean disponible();

    /** Correo de emision. Solo se publica si el SIN valido la factura con 908. */
    Envio facturaEmitida(RegistroFactura registro);

    boolean facturaAnulada(RegistroFactura registro);

    boolean facturaRevertida(RegistroFactura registro);

    /** Un correo, el que corresponde al estado SIN actual. Cada llamada publica uno. */
    boolean reenviar(RegistroFactura registro);

    /** OMITIDO: la factura no corresponde. FALLIDO: no se pudo generar o publicar. */
    enum Envio { PUBLICADO, OMITIDO, FALLIDO }
}
