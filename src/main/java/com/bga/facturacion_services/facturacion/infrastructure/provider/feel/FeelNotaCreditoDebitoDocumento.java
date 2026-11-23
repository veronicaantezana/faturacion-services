package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.application.feel.DocumentoFeel;
import com.bga.facturacion_services.facturacion.domain.DatosNotaCredito;
import com.bga.facturacion_services.facturacion.domain.Factura;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class FeelNotaCreditoDebitoDocumento implements DocumentoFeel {
    public int sector() { return 24; }
    public String claveSobre() { return "notaCreditoDebito"; }

    public boolean admite(Factura factura) {
        return factura.codigoDocumentoSector() == 24;
    }

    public Map<String, Object> armar(Factura factura) {
        DatosNotaCredito nota = factura.feel().notaCreditoDebito();
        var venta = factura.venta();
        var cabecera = CuerpoVentaFeel.hastaCodigoCliente(factura, "numeroNotaCreditoDebito")
                .poner("numeroFactura", nota.numeroFacturaOriginal())
                .poner("numeroAutorizacionCuf", nota.numeroAutorizacionCuf())
                .poner("fechaEmisionFactura", CuerpoVentaFeel.fecha(nota.fechaEmisionFactura()))
                .poner("montoTotalOriginal", nota.montoTotalOriginal())
                .poner("montoTotalDevuelto", nota.montoTotalDevuelto())
                .poner("montoDescuentoCreditoDebito", nota.montoDescuentoCreditoDebito())
                .poner("montoEfectivoCreditoDebito", nota.montoEfectivoCreditoDebito())
                .poner("codigoExcepcion", venta.codigoExcepcion() == null ? 0 : venta.codigoExcepcion())
                .poner("leyenda", null)
                .poner("usuario", factura.usuario())
                .poner("codigoDocumentoSector", sector());
        return Map.of("cabecera", cabecera.campos(), "detalle", CuerpoVentaFeel.detalle(factura, 2));
    }
}
