package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.domain.Factura;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cabecera y detalle compartidos por los sectores cuyo XSD sigue el de compra-venta. */
final class CuerpoVentaFeel {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private CuerpoVentaFeel() {}

    static CabeceraFeel hastaCodigoCliente(Factura factura, String claveNumero) {
        long nit = FeelConversiones.nit(factura.emisor().nit());
        return new CabeceraFeel()
                .poner("nitEmisor", nit)
                .poner("razonSocialEmisor", factura.emisor().razonSocial())
                .poner("municipio", FeelConversiones.vacio(factura.emisor().municipio()))
                .poner("telefono", FeelConversiones.vacio(factura.emisor().telefono()))
                .poner(claveNumero, factura.feel().numeroFacturaEnCabecera(factura.numero()))
                .poner("cuf", "")
                .poner("cufd", "")
                .poner("codigoSucursal", factura.emisor().sucursal())
                .poner("direccion", FeelConversiones.vacio(factura.emisor().direccion()))
                .poner("codigoPuntoVenta", factura.emisor().puntoVenta())
                .poner("fechaEmision", FECHA.format(factura.fecha()))
                .poner("nombreRazonSocial", factura.cliente().razonSocial())
                .poner("codigoTipoDocumentoIdentidad", FeelConversiones.tipoDocumentoIdentidad(factura.cliente()))
                .poner("numeroDocumento", factura.cliente().documento())
                .poner("complemento", FeelConversiones.vacio(factura.cliente().complemento()))
                .poner("codigoCliente", factura.cliente().documento());
    }

    static CabeceraFeel hastaNumeroTarjeta(Factura factura) {
        var venta = factura.venta();
        return hastaCodigoCliente(factura, "numeroFactura")
                .poner("codigoMetodoPago", FeelConversiones.codigoMetodoPago(factura))
                .poner("numeroTarjeta", FeelConversiones.tarjeta(venta.numeroTarjeta()));
    }

    static String fecha(java.time.OffsetDateTime momento) {
        return FECHA.format(momento);
    }

    static void montos(CabeceraFeel cabecera, Factura factura) {
        var venta = factura.venta();
        cabecera.poner("montoTotal", factura.total())
                .poner("montoTotalSujetoIva", factura.totalSujetoIva())
                .poner("codigoMoneda", FeelConversiones.codigoMoneda(factura))
                .poner("tipoCambio", venta.tipoCambio())
                .poner("montoTotalMoneda", venta.montoTotalMoneda());
    }

    static void cierre(CabeceraFeel cabecera, Factura factura, int sector) {
        var venta = factura.venta();
        cabecera.poner("descuentoAdicional", FeelConversiones.ceroNulo(factura.descuentoAdicional()))
                .poner("codigoExcepcion", venta.codigoExcepcion() == null ? 0 : venta.codigoExcepcion())
                .poner("cafc", FeelConversiones.vacio(venta.cafc()))
                .poner("leyenda", null)
                .poner("usuario", factura.usuario())
                .poner("codigoDocumentoSector", sector);
    }

    static List<Map<String, Object>> detalle(Factura factura) {
        return detalle(factura, null);
    }

    static List<Map<String, Object>> detalle(Factura factura, Integer codigoDetalleTransaccion) {
        var lineas = new ArrayList<Map<String, Object>>();
        for (var linea : factura.detalle()) {
            var item = new LinkedHashMap<String, Object>();
            item.put("actividadEconomica", linea.item().actividad());
            item.put("codigoProductoSin", Long.valueOf(linea.item().codigoSin()));
            item.put("codigoProducto", linea.item().codigo());
            item.put("descripcion", linea.item().descripcion());
            item.put("cantidad", linea.item().cantidad());
            item.put("unidadMedida", linea.item().unidadMedida());
            item.put("precioUnitario", linea.item().precioUnitario());
            item.put("montoDescuento", linea.item().descuento() == null ? BigDecimal.ZERO.setScale(2) : linea.item().descuento());
            item.put("subTotal", linea.subtotal());
            if (codigoDetalleTransaccion != null) item.put("codigoDetalleTransaccion", codigoDetalleTransaccion);
            lineas.add(item);
        }
        return lineas;
    }
}
