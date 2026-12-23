package com.bga.facturacion_services.facturacion.infrastructure.pdf;

import com.bga.facturacion_services.facturacion.domain.DatosNotaCredito;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import java.awt.Color;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Sector 24. Hoja de nota de crédito-débito: factura original y devolución por separado. */
final class PdfNotaCreditoDebito implements ModeloPdf {
    private static final DateTimeFormatter COMPACTA = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final ObjectMapper JSON = new ObjectMapper();

    public boolean admite(int codigoDocumentoSector) {
        return codigoDocumentoSector == 24;
    }

    public void escribir(Document documento, Factura factura, String cuf, String leyenda, String jsonEnvio) throws Exception {
        Nota nota = armar(factura, jsonEnvio);
        documento.add(HojaFiscal.cabecera(factura, cuf, "NOTA N°"));
        documento.add(HojaFiscal.espacio(8));
        documento.add(HojaFiscal.centrado("NOTA CRÉDITO - DÉBITO", HojaFiscal.TITULO));
        documento.add(HojaFiscal.espacio(8));
        documento.add(cliente(factura, nota));
        documento.add(HojaFiscal.espacio(8));
        documento.add(seccion("DATOS FACTURA ORIGINAL"));
        documento.add(detalle(nota.original()));
        documento.add(totalesDerecha(List.of("MONTO TOTAL ORIGINAL Bs"), List.of(nota.montoOriginal())));
        documento.add(HojaFiscal.espacio(8));
        documento.add(seccion("DATOS DE LA DEVOLUCIÓN O RESCISIÓN"));
        documento.add(detalle(nota.devuelto()));
        documento.add(totalesDerecha(
                List.of("MONTO TOTAL DEVUELTO Bs", "MONTO EFECTIVO DÉBITO-CRÉDITO Bs"),
                List.of(nota.montoDevuelto(), nota.montoEfectivo())));
        documento.add(HojaFiscal.espacio(6));
        documento.add(HojaFiscal.sinBorde(HojaFiscal.literal(nota.montoDevuelto(), "Bolivianos"), HojaFiscal.TEXTO_NEGRITA, Element.ALIGN_LEFT));
        documento.add(HojaFiscal.espacio(12));
        documento.add(HojaFiscal.centrado("ESTA FACTURA CONTRIBUYE AL DESARROLLO DEL PAÍS, EL USO ILÍCITO SERÁ SANCIONADO PENALMENTE DE ACUERDO A LEY", HojaFiscal.LEYENDA));
        if (leyenda != null && !leyenda.isBlank()) {
            documento.add(HojaFiscal.espacio(4));
            documento.add(HojaFiscal.centrado(leyenda, HojaFiscal.LEYENDA));
        }
        documento.add(HojaFiscal.espacio(8));
        documento.add(HojaFiscal.centrado("\"Este documento es la Representación Gráfica de un Documento Fiscal Digital emitido en una modalidad de facturación en línea\"", HojaFiscal.LEYENDA));
        documento.add(HojaFiscal.espacio(6));
        documento.add(HojaFiscal.cierre(factura, cuf));
    }

    private static PdfPTable cliente(Factura factura, Nota nota) {
        var tabla = new PdfPTable(new float[]{22, 38, 18, 22});
        tabla.setWidthPercentage(100);
        var fecha = factura.fecha().atZoneSameInstant(HojaFiscal.LA_PAZ).format(HojaFiscal.FECHA);
        var documento = HojaFiscal.texto(factura.cliente().documento());
        HojaFiscal.filaCliente(tabla, "Fecha:", fecha, "NIT/CI/CEX:", documento);
        HojaFiscal.filaCliente(tabla, "Nombre/Razón Social:", HojaFiscal.texto(factura.cliente().razonSocial()), "Cod. Cliente:", documento);
        HojaFiscal.filaCliente(tabla, "N° Factura:", nota.numeroFactura(), "Fecha Factura:", nota.fechaFactura());
        var etiqueta = new PdfPCell(new Phrase("N° Autorización/CUF:", HojaFiscal.TEXTO_NEGRITA));
        etiqueta.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        etiqueta.setPadding(2);
        tabla.addCell(etiqueta);
        var cuf = new PdfPCell(new Phrase(nota.cufFactura(), HojaFiscal.TEXTO));
        cuf.setColspan(3);
        cuf.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        cuf.setPadding(2);
        tabla.addCell(cuf);
        return tabla;
    }

    private static PdfPTable seccion(String titulo) {
        var tabla = new PdfPTable(1);
        tabla.setWidthPercentage(100);
        tabla.setSpacingBefore(4);
        tabla.setSpacingAfter(2);
        tabla.addCell(HojaFiscal.sinBorde(titulo, HojaFiscal.TEXTO_NEGRITA, Element.ALIGN_LEFT));
        return tabla;
    }

    private static PdfPTable detalle(List<Linea> lineas) {
        var tabla = new PdfPTable(new float[]{14, 10, 14, 26, 12, 12, 12});
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);
        for (var titulo : new String[]{"CÓDIGO PRODUCTO", "CANTIDAD", "UNIDAD DE MEDIDA", "DESCRIPCIÓN", "PRECIO UNITARIO", "DESCUENTO", "SUBTOTAL"}) {
            tabla.addCell(HojaFiscal.caja(titulo, HojaFiscal.CABECERA, Element.ALIGN_CENTER, new Color(245, 245, 245)));
        }
        for (var linea : lineas) {
            tabla.addCell(HojaFiscal.caja(linea.codigo(), HojaFiscal.TEXTO, Element.ALIGN_CENTER, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(linea.cantidad()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(linea.unidad(), HojaFiscal.TEXTO, Element.ALIGN_CENTER, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(linea.descripcion(), HojaFiscal.TEXTO, Element.ALIGN_LEFT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(linea.precio()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(linea.descuento()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
            tabla.addCell(HojaFiscal.caja(HojaFiscal.monto(linea.subtotal()), HojaFiscal.TEXTO, Element.ALIGN_RIGHT, Color.WHITE));
        }
        return tabla;
    }

    private static PdfPTable totalesDerecha(List<String> etiquetas, List<BigDecimal> montos) {
        var caja = new PdfPTable(new float[]{70, 30});
        caja.setWidthPercentage(100);
        for (int i = 0; i < etiquetas.size(); i++) HojaFiscal.filaTotal(caja, etiquetas.get(i), montos.get(i));
        var tabla = new PdfPTable(new float[]{46, 54});
        tabla.setWidthPercentage(100);
        var vacio = new PdfPCell();
        vacio.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        tabla.addCell(vacio);
        var celda = new PdfPCell(caja);
        celda.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        tabla.addCell(celda);
        return tabla;
    }

    private static Nota armar(Factura factura, String jsonEnvio) {
        JsonNode cabecera = cabecera(jsonEnvio);
        if (cabecera != null) return desdeJson(cabecera, detalle(jsonEnvio));
        DatosNotaCredito datos = factura.feel() == null ? null : factura.feel().notaCreditoDebito();
        List<Linea> devuelto = factura.detalle().stream().map(PdfNotaCreditoDebito::linea).toList();
        BigDecimal original = datos == null || datos.montoTotalOriginal() == null ? BigDecimal.ZERO : datos.montoTotalOriginal();
        BigDecimal montoDevuelto = datos == null || datos.montoTotalDevuelto() == null ? factura.total() : datos.montoTotalDevuelto();
        BigDecimal efectivo = datos == null || datos.montoEfectivoCreditoDebito() == null ? BigDecimal.ZERO : datos.montoEfectivoCreditoDebito();
        String fecha = datos == null || datos.fechaEmisionFactura() == null
                ? ""
                : datos.fechaEmisionFactura().atZoneSameInstant(HojaFiscal.LA_PAZ).format(HojaFiscal.FECHA);
        return new Nota(
                datos == null ? "" : String.valueOf(datos.numeroFacturaOriginal()),
                datos == null ? "" : HojaFiscal.texto(datos.numeroAutorizacionCuf()),
                fecha,
                original,
                montoDevuelto,
                efectivo,
                lineasOriginales(factura, original, montoDevuelto),
                devuelto);
    }

    /** La misma regla con la que se arma el envío a FEEL: copia si es el total, una línea con el monto original si es parcial. */
    private static List<Linea> lineasOriginales(Factura factura, BigDecimal original, BigDecimal devuelto) {
        if (factura.detalle().isEmpty()) return List.of();
        if (devuelto.compareTo(original) == 0) return factura.detalle().stream().map(PdfNotaCreditoDebito::linea).toList();
        Factura.Item producto = factura.detalle().get(0).item();
        return List.of(new Linea(producto.codigo(), BigDecimal.ONE, String.valueOf(producto.unidadMedida()),
                producto.descripcion(), original, BigDecimal.ZERO, original));
    }

    private static Nota desdeJson(JsonNode cabecera, JsonNode detalle) {
        var original = new ArrayList<Linea>();
        var devuelto = new ArrayList<Linea>();
        if (detalle != null && detalle.isArray()) {
            for (JsonNode item : detalle) {
                Linea linea = new Linea(
                        texto(item, "codigoProducto"),
                        decimal(item, "cantidad"),
                        texto(item, "unidadMedida"),
                        texto(item, "descripcion"),
                        decimal(item, "precioUnitario"),
                        decimal(item, "montoDescuento"),
                        decimal(item, "subTotal"));
                if (item.path("codigoDetalleTransaccion").asInt() == 1) original.add(linea);
                else devuelto.add(linea);
            }
        }
        return new Nota(
                texto(cabecera, "numeroFactura"),
                texto(cabecera, "numeroAutorizacionCuf"),
                fecha(texto(cabecera, "fechaEmisionFactura")),
                decimal(cabecera, "montoTotalOriginal"),
                decimal(cabecera, "montoTotalDevuelto"),
                decimal(cabecera, "montoEfectivoCreditoDebito"),
                original,
                devuelto);
    }

    private static JsonNode cabecera(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            JsonNode nodo = JSON.readTree(json).path("notaCreditoDebito").path("cabecera");
            return nodo.isObject() ? nodo : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static JsonNode detalle(String json) {
        try {
            return JSON.readTree(json).path("notaCreditoDebito").path("detalle");
        } catch (Exception ex) {
            return null;
        }
    }

    private static Linea linea(Factura.Linea linea) {
        Factura.Item item = linea.item();
        return new Linea(item.codigo(), item.cantidad(), String.valueOf(item.unidadMedida()), item.descripcion(),
                item.precioUnitario(), item.descuento(), linea.subtotal());
    }

    private static String fecha(String compacta) {
        if (compacta == null || compacta.length() < 14) return "";
        try {
            String base = compacta.length() >= 17 ? compacta.substring(0, 17) : compacta.substring(0, 14) + "000";
            OffsetDateTime momento = LocalDateTime.parse(base, COMPACTA).atOffset(ZoneOffset.ofHours(-4));
            return momento.format(HojaFiscal.FECHA);
        } catch (RuntimeException ex) {
            return "";
        }
    }

    private static String texto(JsonNode nodo, String campo) {
        return HojaFiscal.texto(nodo.path(campo).asText(""));
    }

    private static BigDecimal decimal(JsonNode nodo, String campo) {
        try {
            return new BigDecimal(nodo.path(campo).asText("0"));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private record Linea(String codigo, BigDecimal cantidad, String unidad, String descripcion,
                         BigDecimal precio, BigDecimal descuento, BigDecimal subtotal) {}

    private record Nota(String numeroFactura, String cufFactura, String fechaFactura,
                        BigDecimal montoOriginal, BigDecimal montoDevuelto, BigDecimal montoEfectivo,
                        List<Linea> original, List<Linea> devuelto) {}
}
