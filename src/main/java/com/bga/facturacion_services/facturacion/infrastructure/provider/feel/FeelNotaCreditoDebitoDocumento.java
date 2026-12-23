package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.application.feel.DocumentoFeel;
import com.bga.facturacion_services.facturacion.domain.DatosNotaCredito;
import com.bga.facturacion_services.facturacion.domain.Factura;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
        var detalle = new ArrayList<Map<String, Object>>();
        detalle.addAll(lineasDeLaFacturaOriginal(factura, nota));
        detalle.addAll(CuerpoVentaFeel.detalle(factura, 2));
        return Map.of("cabecera", cabecera.campos(), "detalle", detalle);
    }

    /** El 1 es la factura original. El detalle que carga el usuario es solo la devolución, el 2. */
    private static List<Map<String, Object>> lineasDeLaFacturaOriginal(Factura factura, DatosNotaCredito nota) {
        BigDecimal devuelto = factura.detalle().stream()
                .map(Factura.Linea::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (devuelto.compareTo(nota.montoTotalOriginal()) == 0)
            return CuerpoVentaFeel.detalle(factura, 1);
        Factura.Item producto = factura.detalle().get(0).item();
        var linea = new LinkedHashMap<String, Object>();
        linea.put("actividadEconomica", producto.actividad());
        linea.put("codigoProductoSin", Long.valueOf(producto.codigoSin()));
        linea.put("codigoProducto", producto.codigo());
        linea.put("descripcion", producto.descripcion());
        linea.put("cantidad", BigDecimal.ONE);
        linea.put("unidadMedida", producto.unidadMedida());
        linea.put("precioUnitario", nota.montoTotalOriginal());
        linea.put("montoDescuento", BigDecimal.ZERO.setScale(2));
        linea.put("subTotal", nota.montoTotalOriginal());
        linea.put("codigoDetalleTransaccion", 1);
        return List.of(linea);
    }
}
