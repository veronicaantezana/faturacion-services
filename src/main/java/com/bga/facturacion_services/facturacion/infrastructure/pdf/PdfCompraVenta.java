package com.bga.facturacion_services.facturacion.infrastructure.pdf;

import com.bga.facturacion_services.facturacion.domain.Factura;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import java.awt.Color;
import java.math.BigDecimal;

/** Sectores 1 y 15. La entidad financiera usa esta misma hoja, sin gift card. */
final class PdfCompraVenta implements ModeloPdf {
    public boolean admite(int codigoDocumentoSector) {
        return codigoDocumentoSector == 1 || codigoDocumentoSector == 15;
    }

    public void escribir(Document documento, Factura factura, String cuf, String leyenda, String jsonEnvio) throws Exception {
        documento.add(HojaFiscal.cabecera(factura, cuf, "FACTURA N°"));
        documento.add(HojaFiscal.espacio(10));
        documento.add(HojaFiscal.centrado("FACTURA", HojaFiscal.TITULO));
        documento.add(HojaFiscal.centrado("(Con Derecho a Credito Fiscal)", HojaFiscal.SUBTITULO));
        documento.add(HojaFiscal.espacio(10));
        documento.add(cliente(factura));
        documento.add(HojaFiscal.espacio(8));
        documento.add(detalle(factura));
        documento.add(HojaFiscal.espacio(6));
        documento.add(totales(factura));
        HojaFiscal.cerrar(documento, factura, cuf, leyenda);
    }

    private static PdfPTable cliente(Factura factura) {
        var tabla = new PdfPTable(new float[]{22, 38, 18, 22});
        tabla.setWidthPercentage(100);
        var fecha = factura.fecha().atZoneSameInstant(HojaFiscal.LA_PAZ).format(HojaFiscal.FECHA);
        tabla.addCell(HojaFiscal.sinBorde("Fecha:", HojaFiscal.TEXTO_NEGRITA, Element.ALIGN_LEFT));
        tabla.addCell(HojaFiscal.sinBorde(fecha, HojaFiscal.TEXTO, Element.ALIGN_LEFT));
        tabla.addCell(HojaFiscal.sinBorde("NIT/CI/CEX:", HojaFiscal.TEXTO_NEGRITA, Element.ALIGN_RIGHT));
        tabla.addCell(HojaFiscal.sinBorde(factura.cliente().documento(), HojaFiscal.TEXTO_NEGRITA, Element.ALIGN_RIGHT));
        tabla.addCell(HojaFiscal.sinBorde("Nombre/Razon Social:", HojaFiscal.TEXTO_NEGRITA, Element.ALIGN_LEFT));
        var nombre = new PdfPCell(new com.lowagie.text.Phrase(HojaFiscal.texto(factura.cliente().razonSocial()), HojaFiscal.TEXTO_NEGRITA));
        nombre.setColspan(3);
        nombre.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        nombre.setPadding(3);
        tabla.addCell(nombre);
        return tabla;
    }

    private static PdfPTable detalle(Factura factura) {
        var tabla = new PdfPTable(new float[]{14, 10, 28, 12, 10, 8, 8, 12});
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);
        for (var titulo : new String[]{"CODIGO PRODUCTO", "CANTIDAD", "DESCRIPCION", "PRECIO UNITARIO", "DESCUENTO", "ICE %", "ICE ESP.", "SUBTOTAL"}) {
            tabla.addCell(HojaFiscal.caja(titulo, HojaFiscal.CABECERA, Element.ALIGN_CENTER, new Color(245, 245, 245)));
        }
        for (var linea : factura.detalle()) {
            var item = linea.item();
            tabla.addCell(HojaFiscal.caja(item.codigo(), HojaFiscal.TEXTO, Element.ALIGN_CENTER, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(item.cantidad()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(item.descripcion(), HojaFiscal.TEXTO, Element.ALIGN_LEFT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(item.precioUnitario()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(item.descuento()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(BigDecimal.ZERO), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(BigDecimal.ZERO), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(linea.subtotal()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
        }
        return tabla;
    }

    private static PdfPTable totales(Factura factura) {
        var moneda = HojaFiscal.sigla(factura);
        BigDecimal descuento = factura.descuentoAdicional() == null ? BigDecimal.ZERO : factura.descuentoAdicional();
        BigDecimal aPagar = HojaFiscal.aPagar(factura, BigDecimal.ZERO);
        var caja = new PdfPTable(new float[]{70, 30});
        caja.setWidthPercentage(100);
        HojaFiscal.filaTotal(caja, "SUBTOTAL " + moneda, factura.total().add(descuento));
        HojaFiscal.filaTotal(caja, "DESCUENTO " + moneda, descuento);
        HojaFiscal.filaTotal(caja, "TOTAL " + moneda, factura.total());
        HojaFiscal.filaTotal(caja, "MONTO A PAGAR " + moneda, aPagar);
        HojaFiscal.filaTotal(caja, "IMPORTE BASE CREDITO FISCAL", factura.totalSujetoIva());
        return HojaFiscal.conLiteral(factura, aPagar, caja);
    }
}
