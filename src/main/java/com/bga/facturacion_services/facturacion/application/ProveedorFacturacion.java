package com.bga.facturacion_services.facturacion.application;

import com.bga.facturacion_services.facturacion.domain.Factura;

public interface ProveedorFacturacion {
    String codigo();
    boolean simulado();
    ResultadoEmision emitir(Factura factura);

    default String jsonSolicitud(Factura factura) {
        throw new IllegalStateException("Este proveedor no arma el JSON de envio");
    }

    default ResultadoEmision enviarJson(String jsonEnvio) {
        throw new IllegalStateException("Este proveedor no reenvia un JSON ya armado");
    }
}

