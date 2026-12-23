package com.bga.facturacion_services.facturacion.infrastructure.pdf;

import com.bga.facturacion_services.facturacion.domain.Factura;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import java.awt.Color;
import java.math.BigDecimal;

/** Sector 9. Sin derecho a crédito fiscal y sin documento de ajuste. */
final class PdfMonedaExtranjera implements ModeloPdf {
    public boolean admite(int codigoDocumentoSector) {
        return codigoDocumentoSector == 9;
    }

    public void escribir(Document documento, Factura factura, String cuf, String leyenda, String jsonEnvio) throws Exception {
        documento.add(HojaFiscal.cabecera(factura, cuf, "FACTURA N°"));
        documento.add(HojaFiscal.espacio(8));
        documento.add(HojaFiscal.centrado("FACTURA DE COMPRA Y VENTA DE MONEDA EXTRANJERA", HojaFiscal.TITULO_MONEDA));
        documento.add(HojaFiscal.centrado("(Sin Derecho a Crédito Fiscal)", HojaFiscal.SUBTITULO));
        documento.add(HojaFiscal.espacio(8));
        documento.add(cliente(factura));
        documento.add(HojaFiscal.espacio(8));
        documento.add(detalle(factura));
        documento.add(HojaFiscal.espacio(4));
        documento.add(totales(factura));
        documento.add(HojaFiscal.espacio(14));
        documento.add(HojaFiscal.centrado("ESTA FACTURA CONTRIBUYE AL DESARROLLO DEL PAÍS, EL USO ILÍCITO SERÁ SANCIONADO PENALMENTE DE ACUERDO A LEY", HojaFiscal.LEYENDA));
        if (leyenda != null && !leyenda.isBlank()) {
            documento.add(HojaFiscal.espacio(6));
            documento.add(HojaFiscal.centrado(leyenda, HojaFiscal.LEYENDA));
        }
        documento.add(HojaFiscal.espacio(6));
        documento.add(HojaFiscal.cierre(factura, cuf));
    }

    private static PdfPTable cliente(Factura factura) {
        var tabla = new PdfPTable(new float[]{24, 28, 26, 22});
        tabla.setWidthPercentage(100);
        var fecha = factura.fecha().atZoneSameInstant(HojaFiscal.LA_PAZ).format(HojaFiscal.FECHA);
        var feel = factura.feel();
        var venta = factura.venta();
        var oficial = feel.tipoCambioOficial() == null ? venta.tipoCambio() : feel.tipoCambioOficial();
        var ingreso = feel.ingresoDiferenciaCambio() == null ? BigDecimal.ZERO : feel.ingresoDiferenciaCambio();
        HojaFiscal.filaCliente(tabla, "Fecha:", fecha, "NIT/CI/CEX:", HojaFiscal.texto(factura.cliente().documento()));
        HojaFiscal.filaCliente(tabla, "Nombre/Razón Social:", HojaFiscal.texto(factura.cliente().razonSocial()), "Cod. Cliente:", HojaFiscal.texto(factura.cliente().documento()));
        HojaFiscal.filaCliente(tabla, "Tipo Cambio Oficial:", HojaFiscal.cambio(oficial), "Moneda:", HojaFiscal.nombreDivisa(venta.codigoMoneda()));
        HojaFiscal.filaCliente(tabla, "Tipo Cambio C/V:", HojaFiscal.cambio(venta.tipoCambio()), "Ingreso Diferencia:", HojaFiscal.cambio(ingreso));
        return tabla;
    }

    private static PdfPTable detalle(Factura factura) {
        var tabla = new PdfPTable(new float[]{16, 16, 36, 16, 16});
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);
        for (var titulo : new String[]{"CÓDIGO\nSERVICIO", "CANTIDAD", "DESCRIPCIÓN", "PRECIO\nUNITARIO", "SUBTOTAL"}) {
            tabla.addCell(HojaFiscal.caja(titulo, HojaFiscal.CABECERA, Element.ALIGN_CENTER, new Color(245, 245, 245)));
        }
        for (var linea : factura.detalle()) {
            var item = linea.item();
            tabla.addCell(HojaFiscal.caja(HojaFiscal.codigoServicio(item), HojaFiscal.TEXTO, Element.ALIGN_CENTER, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.preciso(item.cantidad()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(item.descripcion(), HojaFiscal.TEXTO, Element.ALIGN_LEFT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.preciso(item.precioUnitario()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.preciso(linea.subtotal()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
        }
        return tabla;
    }

    private static PdfPTable totales(Factura factura) {
        var descuento = factura.descuentoAdicional() == null ? BigDecimal.ZERO : factura.descuentoAdicional();
        var caja = new PdfPTable(new float[]{62, 38});
        caja.setWidthPercentage(100);
        HojaFiscal.filaTotal(caja, "SUBTOTAL Bs", factura.total().add(descuento));
        HojaFiscal.filaTotal(caja, "DESCUENTO Bs", descuento);
        HojaFiscal.filaTotal(caja, "TOTAL Bs", factura.total());

        var tabla = new PdfPTable(new float[]{58, 42});
        tabla.setWidthPercentage(100);
        var literal = HojaFiscal.sinBorde(HojaFiscal.literal(factura.total(), "Bolivianos"), HojaFiscal.TEXTO_NEGRITA, Element.ALIGN_LEFT);
        literal.setVerticalAlignment(Element.ALIGN_MIDDLE);
        tabla.addCell(literal);
        var celda = new PdfPCell(caja);
        celda.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        tabla.addCell(celda);
        return tabla;
    }
}
