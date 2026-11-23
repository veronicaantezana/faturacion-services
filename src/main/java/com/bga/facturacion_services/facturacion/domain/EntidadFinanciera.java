package com.bga.facturacion_services.facturacion.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Sector 15. Mismos items que compra-venta, mas el arrendamiento financiero del XSD. */
public final class EntidadFinanciera implements ReglaFactura {
    public String tipo() { return "ENTIDAD_FINANCIERA"; }

    public Factura construir(UUID id, long numero, OffsetDateTime fecha, Factura.Emisor emisor, SolicitudFactura s) {
        if (s.cliente() == null || s.cliente().tipoDocumento() < 1 || s.cliente().tipoDocumento() > 5
                || vacio(s.cliente().documento()) || vacio(s.usuario()) || s.metodoPago() <= 0)
            throw new IllegalArgumentException("Cliente, documento, usuario y metodo de pago son obligatorios");
        if (s.detalle() == null || s.detalle().isEmpty() || s.detalle().size() > 500)
            throw new IllegalArgumentException("La factura requiere entre 1 y 500 items");
        if (s.montoGiftCard() != null && s.montoGiftCard().signum() > 0)
            throw new IllegalArgumentException("La factura de entidad financiera no lleva gift card");
        List<Factura.Linea> lineas = s.detalle().stream().map(LineasFactura::linea).toList();
        BigDecimal descuento = LineasFactura.dinero(s.descuentoAdicional() == null ? BigDecimal.ZERO : s.descuentoAdicional());
        BigDecimal suma = lineas.stream().map(Factura.Linea::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (descuento.compareTo(suma) >= 0) throw new IllegalArgumentException("El descuento debe ser menor al subtotal");
        BigDecimal total = suma.subtract(descuento).setScale(2, RoundingMode.HALF_UP);
        int moneda = s.codigoMoneda() == null ? 1 : s.codigoMoneda();
        BigDecimal cambio = s.tipoCambio() == null || s.tipoCambio().signum() <= 0
                ? BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP) : s.tipoCambio().setScale(2, RoundingMode.HALF_UP);
        if (moneda <= 0) throw new IllegalArgumentException("Codigo de moneda invalido");
        BigDecimal montoMoneda = total.divide(cambio, 2, RoundingMode.HALF_UP);
        var venta = new Factura.DatosVenta(moneda, cambio, montoMoneda, BigDecimal.ZERO.setScale(2),
                vacio(s.numeroTarjeta()) ? null : s.numeroTarjeta().trim(),
                s.codigoExcepcion(), vacio(s.cafc()) ? null : s.cafc().trim(),
                vacio(s.correo()) ? null : s.correo().trim());
        FeelMetadata feel = s.feel() != null ? s.feel() : FeelMetadata.entidadFinanciera(null);
        return new Factura(id, numero, tipo(), fecha, emisor, s.cliente(), s.metodoPago(), s.usuario(),
                lineas, descuento, total, total, venta, 15, feel);
    }

    private boolean vacio(String valor) { return valor == null || valor.isBlank(); }
}
