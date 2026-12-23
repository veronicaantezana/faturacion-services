package com.bga.facturacion_services.facturacion.infrastructure.pdf;

import com.bga.facturacion_services.facturacion.domain.Factura;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Piezas que comparten todos los formatos: emisor, QR, montos y el texto en letras. */
final class HojaFiscal {
    static final ZoneId LA_PAZ = ZoneId.of("America/La_Paz");
    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.US);
    static final Font TEXTO = new Font(Font.HELVETICA, 8, Font.NORMAL);
    static final Font TEXTO_NEGRITA = new Font(Font.HELVETICA, 8, Font.BOLD);
    static final Font TITULO = new Font(Font.HELVETICA, 14, Font.BOLD);
    static final Font TITULO_MONEDA = new Font(Font.HELVETICA, 11, Font.BOLD);
    static final Font SUBTITULO = new Font(Font.HELVETICA, 8, Font.ITALIC);
    static final Font CABECERA = new Font(Font.HELVETICA, 7, Font.BOLD);
    static final Font LEYENDA = new Font(Font.HELVETICA, 7, Font.NORMAL);
    private static final Font PIE = new Font(Font.HELVETICA, 8, Font.ITALIC);
    private static final String[] UNIDADES = {
            "", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
            "diez", "once", "doce", "trece", "catorce", "quince", "dieciseis", "diecisiete", "dieciocho", "diecinueve"
    };
    private static final String[] DECENAS = {
            "", "", "veinte", "treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa"
    };
    private static final String[] CENTENAS = {
            "", "ciento", "doscientos", "trescientos", "cuatrocientos", "quinientos",
            "seiscientos", "setecientos", "ochocientos", "novecientos"
    };

    private HojaFiscal() {}

    static PdfPTable cabecera(Factura factura, String cuf, String etiquetaNumero) {
        var tabla = new PdfPTable(new float[]{50, 50});
        tabla.setWidthPercentage(100);
        var emisor = factura.emisor();
        var izquierda = new StringBuilder();
        izquierda.append(emisor.razonSocial() == null ? "" : emisor.razonSocial().toUpperCase(Locale.ROOT)).append('\n');
        izquierda.append(emisor.sucursal() == 0 ? "CASA MATRIZ" : "SUCURSAL N. " + emisor.sucursal()).append('\n');
        izquierda.append("No. Punto de Venta ").append(emisor.puntoVenta()).append('\n');
        izquierda.append(texto(emisor.direccion())).append('\n');
        izquierda.append("Teléfono: ").append(texto(emisor.telefono()).isBlank() ? "0" : emisor.telefono()).append('\n');
        izquierda.append(texto(emisor.municipio()).toUpperCase(Locale.ROOT));
        tabla.addCell(sinBorde(izquierda.toString(), TEXTO_NEGRITA, Element.ALIGN_CENTER));

        var derecha = new PdfPTable(new float[]{108, 92});
        derecha.setTotalWidth(200);
        derecha.setLockedWidth(true);
        datoDerecha(derecha, "NIT", texto(emisor.nit()));
        datoDerecha(derecha, etiquetaNumero, String.valueOf(factura.numero()));
        var lineas = partir(cuf == null ? "" : cuf.trim(), 17).split("\n", -1);
        datoDerecha(derecha, "CÓD. AUTORIZACIÓN", lineas[0]);
        for (int i = 1; i < lineas.length; i++) datoDerecha(derecha, "", lineas[i]);
        var celda = new PdfPCell(derecha);
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setPadding(0);
        celda.setHorizontalAlignment(Element.ALIGN_RIGHT);
        celda.setVerticalAlignment(Element.ALIGN_TOP);
        tabla.addCell(celda);
        return tabla;
    }

    private static void datoDerecha(PdfPTable tabla, String etiqueta, String valor) {
        tabla.addCell(dato(etiqueta, Element.ALIGN_LEFT));
        tabla.addCell(dato(valor, Element.ALIGN_RIGHT));
    }

    private static PdfPCell dato(String texto, int alineacion) {
        var celda = new PdfPCell(new Phrase(texto == null ? "" : texto, TEXTO_NEGRITA));
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setHorizontalAlignment(alineacion);
        celda.setVerticalAlignment(Element.ALIGN_TOP);
        celda.setPadding(1);
        celda.setNoWrap(true);
        return celda;
    }

    static void filaCliente(PdfPTable tabla, String etiqueta, String valor, String etiquetaDerecha, String valorDerecha) {
        tabla.addCell(sinBorde(etiqueta, TEXTO_NEGRITA, Element.ALIGN_LEFT));
        tabla.addCell(sinBorde(valor, TEXTO, Element.ALIGN_LEFT));
        tabla.addCell(sinBorde(etiquetaDerecha, TEXTO_NEGRITA, Element.ALIGN_RIGHT));
        tabla.addCell(sinBorde(valorDerecha, TEXTO_NEGRITA, Element.ALIGN_RIGHT));
    }

    static void filaTotal(PdfPTable tabla, String etiqueta, BigDecimal monto) {
        tabla.addCell(caja(etiqueta, TEXTO_NEGRITA, Element.ALIGN_LEFT, Color.WHITE));
        tabla.addCell(caja(monto(monto), TEXTO_NEGRITA, Element.ALIGN_RIGHT, Color.WHITE));
    }

    static PdfPTable conLiteral(Factura factura, BigDecimal aPagar, PdfPTable caja) {
        var tabla = new PdfPTable(new float[]{46, 54});
        tabla.setWidthPercentage(100);
        tabla.addCell(sinBorde(literal(aPagar, nombreMoneda(factura)), TEXTO_NEGRITA, Element.ALIGN_LEFT));
        var celda = new PdfPCell(caja);
        celda.setBorder(Rectangle.NO_BORDER);
        tabla.addCell(celda);
        return tabla;
    }

    static void cerrar(Document documento, Factura factura, String cuf, String leyenda) throws Exception {
        documento.add(espacio(16));
        documento.add(centrado("ESTA FACTURA CONTRIBUYE AL DESARROLLO DEL PAIS, EL USO ILICITO SERA SANCIONADO PENALMENTE DE ACUERDO A LEY", LEYENDA));
        if (leyenda != null && !leyenda.isBlank()) {
            documento.add(espacio(6));
            documento.add(centrado(leyenda, LEYENDA));
        }
        documento.add(espacio(10));
        documento.add(cierre(factura, cuf));
    }

    static PdfPTable cierre(Factura factura, String cuf) throws Exception {
        var tabla = new PdfPTable(new float[]{78, 22});
        tabla.setWidthPercentage(100);
        var cita = new Paragraph("\"Este documento es una impresion de un Documento Digital emitido en una Modalidad de Facturacion en Linea\"", PIE);
        cita.setAlignment(Element.ALIGN_CENTER);
        var celda = new PdfPCell();
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        celda.addElement(cita);
        tabla.addCell(celda);
        var qr = new PdfPCell(codigoQr(factura, cuf), true);
        qr.setBorder(Rectangle.NO_BORDER);
        qr.setHorizontalAlignment(Element.ALIGN_RIGHT);
        tabla.addCell(qr);
        return tabla;
    }

    static BigDecimal aPagar(Factura factura, BigDecimal gift) {
        BigDecimal aPagar = factura.total().subtract(gift == null ? BigDecimal.ZERO : gift);
        return aPagar.signum() < 0 ? BigDecimal.ZERO : aPagar;
    }

    static String sigla(Factura factura) {
        return factura.venta() != null && factura.venta().codigoMoneda() == 2 ? "USD" : "Bs";
    }

    static String nombreMoneda(Factura factura) {
        return factura.venta() != null && factura.venta().codigoMoneda() == 2 ? "Dolares" : "Bolivianos";
    }

    static String nombreDivisa(int codigo) {
        return switch (codigo) {
            case 2 -> "DOLAR";
            case 1 -> "BOLIVIANO";
            default -> "CODIGO " + codigo;
        };
    }

    static PdfPCell caja(String texto, Font fuente, int alineacion, Color fondo) {
        var parrafo = new Paragraph(texto == null ? "" : texto, fuente);
        parrafo.setAlignment(alineacion);
        var celda = new PdfPCell(parrafo);
        celda.setHorizontalAlignment(alineacion);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        celda.setPadding(4);
        celda.setBackgroundColor(fondo);
        celda.setBorderWidth(0.6f);
        celda.setBorderColor(Color.BLACK);
        return celda;
    }

    static PdfPCell sinBorde(String texto, Font fuente, int alineacion) {
        var parrafo = new Paragraph(texto == null ? "" : texto, fuente);
        parrafo.setAlignment(alineacion);
        var celda = new PdfPCell();
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setPadding(2);
        celda.addElement(parrafo);
        return celda;
    }

    static Paragraph centrado(String texto, Font fuente) {
        var parrafo = new Paragraph(texto, fuente);
        parrafo.setAlignment(Element.ALIGN_CENTER);
        parrafo.setSpacingAfter(2);
        return parrafo;
    }

    static Paragraph espacio(float puntos) {
        var parrafo = new Paragraph(" ");
        parrafo.setSpacingBefore(puntos);
        parrafo.setSpacingAfter(0);
        return parrafo;
    }

    static String literal(BigDecimal monto, String moneda) {
        var normalizado = (monto == null ? BigDecimal.ZERO : monto).setScale(2, RoundingMode.HALF_UP);
        long enteros = normalizado.longValue();
        int centavos = normalizado.remainder(BigDecimal.ONE).movePointRight(2).abs().intValue();
        var palabras = enteros == 1 ? "Un" : capitalizar(enLetras(enteros));
        return "Son: " + palabras + " " + String.format("%02d", centavos) + "/100 " + moneda;
    }

    static String enLetras(long numero) {
        if (numero == 0) return "cero";
        if (numero < 20) return UNIDADES[(int) numero];
        if (numero < 30) return numero == 20 ? "veinte" : "veinti" + (numero == 21 ? "un" : UNIDADES[(int) numero - 20]);
        if (numero < 100) {
            long resto = numero % 10;
            return DECENAS[(int) (numero / 10)] + (resto == 0 ? "" : " y " + (resto == 1 ? "un" : UNIDADES[(int) resto]));
        }
        if (numero == 100) return "cien";
        if (numero < 1000) {
            long resto = numero % 100;
            return CENTENAS[(int) (numero / 100)] + (resto == 0 ? "" : " " + enLetras(resto));
        }
        if (numero < 2000) return "mil" + (numero % 1000 == 0 ? "" : " " + enLetras(numero % 1000));
        if (numero < 1_000_000) {
            long resto = numero % 1000;
            return enLetras(numero / 1000) + " mil" + (resto == 0 ? "" : " " + enLetras(resto));
        }
        if (numero < 2_000_000) return "un millon" + (numero % 1_000_000 == 0 ? "" : " " + enLetras(numero % 1_000_000));
        long resto = numero % 1_000_000;
        return enLetras(numero / 1_000_000) + " millones" + (resto == 0 ? "" : " " + enLetras(resto));
    }

    static String texto(String valor) { return valor == null ? "" : valor; }

    static String monto(BigDecimal valor) {
        return formato("#,##0.00", valor);
    }

    static String preciso(BigDecimal valor) {
        return formato("#,##0.00000", valor);
    }

    static String cambio(BigDecimal valor) {
        return formato("#,##0.00", valor);
    }

    static String codigoServicio(Factura.Item item) {
        String actividad = texto(item.actividad());
        String codigo = texto(item.codigo());
        if (!actividad.isBlank() && !codigo.isBlank()) return actividad + "/" + codigo;
        return codigo.isBlank() ? texto(item.codigoSin()) : codigo;
    }

    private static String formato(String patron, BigDecimal valor) {
        var formato = new DecimalFormat(patron);
        var simbolos = new DecimalFormatSymbols(Locale.US);
        formato.setDecimalFormatSymbols(simbolos);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato.format(valor == null ? BigDecimal.ZERO : valor);
    }

    private static String capitalizar(String texto) {
        if (texto == null || texto.isBlank()) return "";
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    private static String partir(String valor, int ancho) {
        if (valor.isEmpty()) return "";
        var lineas = new StringBuilder();
        for (int i = 0; i < valor.length(); i += ancho) {
            if (i > 0) lineas.append('\n');
            lineas.append(valor, i, Math.min(valor.length(), i + ancho));
        }
        return lineas.toString();
    }

    private static Image codigoQr(Factura factura, String cuf) throws Exception {
        var url = "https://pilotosiat.impuestos.gob.bo/consulta/QR?nit=" + URLEncoder.encode(texto(factura.emisor().nit()), StandardCharsets.UTF_8)
                + "&cuf=" + URLEncoder.encode(texto(cuf), StandardCharsets.UTF_8)
                + "&numero=" + factura.numero() + "&t=2";
        var matriz = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 180, 180);
        var imagen = new BufferedImage(matriz.getWidth(), matriz.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < matriz.getWidth(); x++) {
            for (int y = 0; y < matriz.getHeight(); y++) {
                imagen.setRGB(x, y, matriz.get(x, y) ? 0x000000 : 0xFFFFFF);
            }
        }
        var pdf = Image.getInstance(imagen, null);
        pdf.scaleToFit(78, 78);
        return pdf;
    }
}
