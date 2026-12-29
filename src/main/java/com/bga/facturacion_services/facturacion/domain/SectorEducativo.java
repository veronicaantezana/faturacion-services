package com.bga.facturacion_services.facturacion.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Sector 11. Misma cabecera que compra-venta, mas el estudiante y el periodo del XSD. */
public final class SectorEducativo implements ReglaFactura {
    public String tipo() { return "SECTOR_EDUCATIVO"; }

    public Factura construir(UUID id, long numero, OffsetDateTime fecha, Factura.Emisor emisor, SolicitudFactura s) {
        if (s.cliente() == null || s.cliente().tipoDocumento() < 1 || s.cliente().tipoDocumento() > 5
                || vacio(s.cliente().documento()) || vacio(s.usuario()) || s.metodoPago() <= 0)
            throw new IllegalArgumentException("Cliente, documento, usuario y metodo de pago son obligatorios");
        if (s.detalle() == null || s.detalle().isEmpty() || s.detalle().size() > 500)
            throw new IllegalArgumentException("La factura requiere entre 1 y 500 items");
        String periodo = s.feel() == null ? null : s.feel().periodoFacturado();
        if (vacio(periodo) || periodo.trim().length() > 50)
            throw new IllegalArgumentException("El periodo facturado es obligatorio y admite hasta 50 caracteres");
        String estudiante = s.feel().nombreEstudiante();
        if (estudiante != null && estudiante.trim().length() > 50)
            throw new IllegalArgumentException("El nombre del estudiante admite hasta 50 caracteres");
        List<Factura.Linea> lineas = s.detalle().stream().map(LineasFactura::linea).toList();
        BigDecimal descuento = LineasFactura.dinero(s.descuentoAdicional() == null ? BigDecimal.ZERO : s.descuentoAdicional());
        BigDecimal suma = lineas.stream().map(Factura.Linea::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (descuento.compareTo(suma) >= 0) throw new IllegalArgumentException("El descuento debe ser menor al subtotal");
        BigDecimal total = suma.subtract(descuento).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gift = LineasFactura.dinero(s.montoGiftCard() == null ? BigDecimal.ZERO : s.montoGiftCard());
        if (gift.compareTo(total) > 0) throw new IllegalArgumentException("La Gift Card no puede superar el total");
        int moneda = s.codigoMoneda() == null ? 1 : s.codigoMoneda();
        BigDecimal cambio = s.tipoCambio() == null || s.tipoCambio().signum() <= 0
                ? BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP) : s.tipoCambio().setScale(2, RoundingMode.HALF_UP);
        if (moneda <= 0) throw new IllegalArgumentException("Codigo de moneda invalido");
        BigDecimal sujeto = total.subtract(gift).setScale(2, RoundingMode.HALF_UP);
        BigDecimal montoMoneda = total.divide(cambio, 2, RoundingMode.HALF_UP);
        var venta = new Factura.DatosVenta(moneda, cambio, montoMoneda, gift, vacioNulo(s.numeroTarjeta()),
                s.codigoExcepcion(), vacioNulo(s.cafc()), vacioNulo(s.correo()));
        FeelMetadata feel = FeelMetadata.sectorEducativo(vacioNulo(estudiante), periodo.trim());
        if (s.feel() != null && s.feel().esLote())
            feel = feel.conLote(true, s.feel().idLoteErp(), s.feel().ultFacturaLote());
        return new Factura(id, numero, tipo(), fecha, emisor, s.cliente(), s.metodoPago(), s.usuario(),
                lineas, descuento, total, sujeto, venta, 11, feel);
    }

    private boolean vacio(String valor) { return valor == null || valor.isBlank(); }
    private String vacioNulo(String valor) { return vacio(valor) ? null : valor.trim(); }
}
