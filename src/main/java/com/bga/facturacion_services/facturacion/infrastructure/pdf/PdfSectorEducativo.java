package com.bga.facturacion_services.facturacion.infrastructure.pdf;

import com.bga.facturacion_services.facturacion.domain.Factura;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.pdf.PdfPTable;
import java.awt.Color;
import java.math.BigDecimal;

/** Sector 11. Estudiante, periodo, código de cliente y gift card. */
final class PdfSectorEducativo implements ModeloPdf {
    public boolean admite(int codigoDocumentoSector) {
        return codigoDocumentoSector == 11;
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
        BigDecimal gift = gift(factura);
        documento.add(totales(factura, gift));
        HojaFiscal.cerrar(documento, factura, cuf, leyenda);
    }

    private static PdfPTable cliente(Factura factura) {
        var tabla = new PdfPTable(new float[]{24, 36, 18, 22});
        tabla.setWidthPercentage(100);
        var fecha = factura.fecha().atZoneSameInstant(HojaFiscal.LA_PAZ).format(HojaFiscal.FECHA);
        var documento = HojaFiscal.texto(factura.cliente().documento());
        var feel = factura.feel();
        HojaFiscal.filaCliente(tabla, "Fecha:", fecha, "NIT/CI/CEX:", documento);
        HojaFiscal.filaCliente(tabla, "Nombre/Razón Social:", HojaFiscal.texto(factura.cliente().razonSocial()), "Cod. Cliente:", documento);
        HojaFiscal.filaCliente(tabla, "Nombre Estudiante:", HojaFiscal.texto(feel.nombreEstudiante()), "Periodo Facturado:", HojaFiscal.texto(feel.periodoFacturado()));
        return tabla;
    }

    private static PdfPTable detalle(Factura factura) {
        var tabla = new PdfPTable(new float[]{14, 10, 16, 24, 12, 12, 12});
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);
        for (var titulo : new String[]{"CODIGO SERVICIO", "CANTIDAD", "UNIDAD DE MEDIDA", "DESCRIPCION", "PRECIO UNITARIO", "DESCUENTO", "SUBTOTAL"}) {
            tabla.addCell(HojaFiscal.caja(titulo, HojaFiscal.CABECERA, Element.ALIGN_CENTER, new Color(245, 245, 245)));
        }
        for (var linea : factura.detalle()) {
            var item = linea.item();
            tabla.addCell(HojaFiscal.caja(item.codigo(), HojaFiscal.TEXTO, Element.ALIGN_CENTER, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(item.cantidad()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(String.valueOf(item.unidadMedida()), HojaFiscal.TEXTO, Element.ALIGN_CENTER, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(item.descripcion(), HojaFiscal.TEXTO, Element.ALIGN_LEFT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(item.precioUnitario()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(item.descuento()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(linea.subtotal()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
        }
        return tabla;
    }

    private static PdfPTable totales(Factura factura, BigDecimal gift) {
        var moneda = HojaFiscal.sigla(factura);
        BigDecimal descuento = factura.descuentoAdicional() == null ? BigDecimal.ZERO : factura.descuentoAdicional();
        BigDecimal aPagar = HojaFiscal.aPagar(factura, gift);
        var caja = new PdfPTable(new float[]{70, 30});
        caja.setWidthPercentage(100);
        HojaFiscal.filaTotal(caja, "SUBTOTAL " + moneda, factura.total().add(descuento));
        HojaFiscal.filaTotal(caja, "DESCUENTO " + moneda, descuento);
        HojaFiscal.filaTotal(caja, "TOTAL " + moneda, factura.total());
        HojaFiscal.filaTotal(caja, "MONTO GIFT CARD " + moneda, gift);
        HojaFiscal.filaTotal(caja, "MONTO A PAGAR " + moneda, aPagar);
        HojaFiscal.filaTotal(caja, "IMPORTE BASE CREDITO FISCAL", factura.totalSujetoIva());
        return HojaFiscal.conLiteral(factura, aPagar, caja);
    }

    private static BigDecimal gift(Factura factura) {
        BigDecimal gift = factura.venta() == null || factura.venta().montoGiftCard() == null
                ? BigDecimal.ZERO : factura.venta().montoGiftCard();
        if (gift.signum() == 0 && factura.totalSujetoIva() != null) {
            BigDecimal diferencia = factura.total().subtract(factura.totalSujetoIva());
            if (diferencia.signum() > 0) gift = diferencia;
        }
        return gift;
    }
}
