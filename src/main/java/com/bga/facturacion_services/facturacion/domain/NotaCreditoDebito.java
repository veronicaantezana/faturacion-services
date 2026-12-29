package com.bga.facturacion_services.facturacion.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Sector 24. Ajusta el crédito fiscal de una factura ya emitida. */
public final class NotaCreditoDebito implements ReglaFactura {
    private static final BigDecimal IVA = new BigDecimal("0.13");

    public String tipo() { return "NOTA_CREDITO_DEBITO"; }

    public Factura construir(UUID id, long numero, OffsetDateTime fecha, Factura.Emisor emisor, SolicitudFactura s) {
        if (s.cliente() == null || s.cliente().tipoDocumento() < 1 || s.cliente().tipoDocumento() > 5
                || vacio(s.cliente().documento()) || vacio(s.usuario()))
            throw new IllegalArgumentException("Cliente, documento y usuario son obligatorios");
        if (s.detalle() == null || s.detalle().isEmpty() || s.detalle().size() > 500)
            throw new IllegalArgumentException("La nota requiere entre 1 y 500 items");
        DatosNotaCredito nota = s.feel() == null ? null : s.feel().notaCreditoDebito();
        if (nota == null || nota.numeroFacturaOriginal() <= 0 || vacio(nota.numeroAutorizacionCuf())
                || nota.fechaEmisionFactura() == null)
            throw new IllegalArgumentException("Falta el numero, el CUF o la fecha de la factura original");
        if (nota.montoTotalOriginal() == null || nota.montoTotalOriginal().signum() <= 0)
            throw new IllegalArgumentException("El monto original tiene que ser mayor que cero");
        List<Factura.Linea> lineas = s.detalle().stream().map(LineasFactura::linea).toList();
        BigDecimal devuelto = lineas.stream().map(Factura.Linea::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal descuento = nota.montoDescuentoCreditoDebito() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : LineasFactura.dinero(nota.montoDescuentoCreditoDebito());
        if (devuelto.compareTo(nota.montoTotalOriginal()) > 0)
            throw new IllegalArgumentException("Lo devuelto en el detalle supera el monto de la factura original");
        if (descuento.compareTo(devuelto) > 0)
            throw new IllegalArgumentException("El descuento de la nota no puede superar la suma de las lineas");
        devuelto = devuelto.subtract(descuento).setScale(2, RoundingMode.HALF_UP);
        BigDecimal efectivo = devuelto.multiply(IVA).setScale(2, RoundingMode.HALF_UP);
        var datos = new DatosNotaCredito(nota.numeroFacturaOriginal(), nota.numeroAutorizacionCuf().trim(),
                nota.fechaEmisionFactura(), LineasFactura.dinero(nota.montoTotalOriginal()), descuento, devuelto, efectivo);
        var venta = new Factura.DatosVenta(0, BigDecimal.ONE.setScale(2), devuelto, BigDecimal.ZERO.setScale(2),
                null, s.codigoExcepcion(), null, vacio(s.correo()) ? null : s.correo().trim());
        FeelMetadata feel = FeelMetadata.notaCreditoDebito(datos);
        if (s.feel() != null && s.feel().esLote())
            feel = feel.conLote(true, s.feel().idLoteErp(), s.feel().ultFacturaLote());
        return new Factura(id, numero, tipo(), fecha, emisor, s.cliente(), 0, s.usuario(),
                lineas, BigDecimal.ZERO.setScale(2), devuelto, devuelto, venta, 24, feel);
    }

    private boolean vacio(String valor) { return valor == null || valor.isBlank(); }
}
