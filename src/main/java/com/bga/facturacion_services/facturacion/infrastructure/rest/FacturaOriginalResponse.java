package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.domain.Factura;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Factura ya emitida por este canal, para armar una nota sin volver a elegir la empresa. */
public record FacturaOriginalResponse(
        long numeroFactura,
        String cuf,
        String fechaEmision,
        String nitEmisor,
        String razonSocialEmisor,
        String municipio,
        String direccion,
        String telefono,
        int codigoSucursal,
        int codigoPuntoVenta,
        int codigoTipoDocumentoIdentidad,
        String numeroDocumento,
        String complemento,
        String nombreRazonSocial,
        String correoCliente,
        int codigoMetodoPago,
        int codigoMoneda,
        BigDecimal tipoCambio,
        BigDecimal montoTotal,
        int codigoDocumentoSector,
        List<Linea> items) {

    public record Linea(
            String codigoProducto,
            long codigoProductoSin,
            String actividadEconomica,
            String descripcion,
            int unidadMedida,
            BigDecimal cantidad,
            BigDecimal precioUnitario,
            BigDecimal montoDescuento,
            BigDecimal subTotal) {}

    public static FacturaOriginalResponse desde(RegistroFactura registro) {
        Factura factura = registro.factura();
        Factura.Emisor emisor = factura.emisor();
        Factura.Cliente cliente = factura.cliente();
        Factura.DatosVenta venta = factura.venta();
        String fecha = factura.fecha() == null
                ? ""
                : factura.fecha().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        return new FacturaOriginalResponse(
                factura.numero(),
                registro.emision().cuf(),
                fecha,
                emisor.nit(),
                emisor.razonSocial(),
                emisor.municipio(),
                emisor.direccion(),
                emisor.telefono(),
                emisor.sucursal(),
                emisor.puntoVenta(),
                cliente.tipoDocumento(),
                cliente.documento(),
                cliente.complemento(),
                cliente.razonSocial(),
                venta.correo(),
                factura.metodoPago(),
                venta.codigoMoneda(),
                venta.tipoCambio(),
                factura.total(),
                factura.codigoDocumentoSector(),
                factura.detalle().stream().map(FacturaOriginalResponse::linea).toList());
    }

    private static Linea linea(Factura.Linea linea) {
        Factura.Item item = linea.item();
        long sin = 0;
        try {
            sin = Long.parseLong(item.codigoSin());
        } catch (NumberFormatException ex) {
            sin = 0;
        }
        return new Linea(item.codigo(), sin, item.actividad(), item.descripcion(), item.unidadMedida(),
                item.cantidad(), item.precioUnitario(), item.descuento(), linea.subtotal());
    }
}
