package com.bga.facturacion_services.facturacion.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Lineas de una factura con items. La usan los sectores que comparten el detalle de compra-venta. */
final class LineasFactura {
    private LineasFactura() {}

    static Factura.Linea linea(Factura.Item i) {
        if (i == null || vacio(i.codigo()) || vacio(i.codigoSin()) || !i.codigoSin().matches("[0-9]+")
                || vacio(i.actividad()) || vacio(i.descripcion()) || i.unidadMedida() <= 0)
            throw new IllegalArgumentException("Datos de producto incompletos");
        if (i.cantidad() == null || i.cantidad().signum() <= 0 || i.cantidad().scale() > 5)
            throw new IllegalArgumentException("Cantidad debe ser positiva con hasta 5 decimales");
        BigDecimal precio = dinero(i.precioUnitario());
        if (precio.signum() <= 0) throw new IllegalArgumentException("Precio debe ser positivo");
        BigDecimal descuento = dinero(i.descuento() == null ? BigDecimal.ZERO : i.descuento());
        BigDecimal subtotal = i.cantidad().multiply(precio).subtract(descuento).setScale(2, RoundingMode.HALF_UP);
        if (subtotal.signum() <= 0) throw new IllegalArgumentException("Descuento de item invalido");
        return new Factura.Linea(new Factura.Item(i.codigo(), i.codigoSin(), i.actividad(), i.descripcion(),
                i.unidadMedida(), i.cantidad(), precio, descuento, i.numeroSerie(), i.numeroImei()), subtotal);
    }

    static BigDecimal dinero(BigDecimal valor) {
        if (valor == null || valor.signum() < 0 || valor.scale() > 2 || valor.precision() > 16)
            throw new IllegalArgumentException("Importe invalido: use valores no negativos con hasta 2 decimales y 16 digitos");
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean vacio(String valor) { return valor == null || valor.isBlank(); }
}
