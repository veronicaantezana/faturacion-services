package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.application.feel.DocumentoFeel;
import com.bga.facturacion_services.facturacion.domain.Factura;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class FeelEntidadFinancieraDocumento implements DocumentoFeel {
    public int sector() { return 15; }
    public String claveSobre() { return "facturaEntidadFinanciera"; }

    public boolean admite(Factura factura) {
        return factura.codigoDocumentoSector() == 15;
    }

    public Map<String, Object> armar(Factura factura) {
        var cabecera = CuerpoVentaFeel.hastaNumeroTarjeta(factura);
        cabecera.poner("montoTotalArrendamientoFinanciero", factura.feel().montoTotalArrendamientoFinanciero());
        CuerpoVentaFeel.montos(cabecera, factura);
        CuerpoVentaFeel.cierre(cabecera, factura, sector());
        return Map.of("cabecera", cabecera.campos(), "detalle", CuerpoVentaFeel.detalle(factura));
    }
}
