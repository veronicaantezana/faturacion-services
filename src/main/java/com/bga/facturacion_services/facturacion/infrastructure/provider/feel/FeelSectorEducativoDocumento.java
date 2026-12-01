package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.application.feel.DocumentoFeel;
import com.bga.facturacion_services.facturacion.domain.Factura;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class FeelSectorEducativoDocumento implements DocumentoFeel {
    public int sector() { return 11; }
    public String claveSobre() { return "facturaColegio"; }

    public boolean admite(Factura factura) {
        return factura.codigoDocumentoSector() == 11;
    }

    public Map<String, Object> armar(Factura factura) {
        var cabecera = CuerpoVentaFeel.hastaCodigoCliente(factura, "numeroFactura")
                .poner("nombreEstudiante", FeelConversiones.vacio(factura.feel().nombreEstudiante()))
                .poner("periodoFacturado", factura.feel().periodoFacturado())
                .poner("codigoMetodoPago", FeelConversiones.codigoMetodoPago(factura))
                .poner("numeroTarjeta", FeelConversiones.tarjeta(factura.venta().numeroTarjeta()));
        CuerpoVentaFeel.montos(cabecera, factura);
        cabecera.poner("montoGiftCard", FeelConversiones.ceroNulo(factura.venta().montoGiftCard()));
        CuerpoVentaFeel.cierre(cabecera, factura, sector());
        return Map.of("cabecera", cabecera.campos(), "detalle", CuerpoVentaFeel.detalle(factura));
    }
}
