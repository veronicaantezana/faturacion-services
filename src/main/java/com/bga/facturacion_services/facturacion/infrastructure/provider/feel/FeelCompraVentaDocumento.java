package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.application.feel.DocumentoFeel;
import com.bga.facturacion_services.facturacion.domain.Factura;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class FeelCompraVentaDocumento implements DocumentoFeel {
    public int sector() { return 1; }
    public String claveSobre() { return "facturaCompraVenta"; }

    public boolean admite(Factura factura) {
        return factura.codigoDocumentoSector() == 1;
    }

    public Map<String, Object> armar(Factura factura) {
        var cabecera = CuerpoVentaFeel.hastaNumeroTarjeta(factura);
        CuerpoVentaFeel.montos(cabecera, factura);
        cabecera.poner("montoGiftCard", FeelConversiones.ceroNulo(factura.venta().montoGiftCard()));
        CuerpoVentaFeel.cierre(cabecera, factura, sector());
        return Map.of("cabecera", cabecera.campos(), "detalle", CuerpoVentaFeel.detalle(factura));
    }
}
