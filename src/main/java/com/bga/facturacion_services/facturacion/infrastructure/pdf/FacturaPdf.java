package com.bga.facturacion_services.facturacion.infrastructure.pdf;

import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.infrastructure.provider.AnulacionFeelDatos;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.List;

/** Elige el formato segun el documento sector y arma el PDF. */
public final class FacturaPdf {
    private static final List<ModeloPdf> MODELOS = List.of(
            new PdfCompraVenta(),
            new PdfMonedaExtranjera(),
            new PdfSectorEducativo(),
            new PdfNotaCreditoDebito());

    private FacturaPdf() {}

    public static byte[] generar(RegistroFactura registro) {
        try (var salida = new ByteArrayOutputStream()) {
            var documento = new Document(PageSize.A4, 32, 32, 28, 28);
            PdfWriter escritor = PdfWriter.getInstance(documento, salida);
            if ("ANULADA".equals(registro.emision().mensaje())) escritor.setPageEvent(new MarcaAnulada());
            documento.open();
            var factura = registro.factura();
            long oficial = AnulacionFeelDatos.numeroOficial(registro.emision().respuestaJson(), factura.numero());
            if (oficial != factura.numero()) factura = factura.conNumero(oficial);
            modelo(factura.codigoDocumentoSector()).escribir(
                    documento, factura, registro.emision().cuf(), leyenda(registro.emision().respuestaJson()), registro.emision().solicitud());
            documento.close();
            return salida.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo generar el PDF de la factura", ex);
        }
    }

    static String enLetras(long numero) {
        return HojaFiscal.enLetras(numero);
    }

    private static ModeloPdf modelo(int sector) {
        for (ModeloPdf modelo : MODELOS) {
            if (modelo.admite(sector)) return modelo;
        }
        return MODELOS.get(0);
    }

    /** Leyenda guardada: la de la cabecera que devolvió FEEL, o la columna LEYENDA del historial. */
    private static String leyenda(String json) {
        if (json == null || json.isBlank()) return "";
        try {
            var raiz = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
            String directa = raiz.path("leyenda").asText("").trim();
            if (!directa.isBlank()) return directa;
            var campos = raiz.fields();
            while (campos.hasNext()) {
                var cabecera = campos.next().getValue().path("cabecera");
                if (!cabecera.isObject()) continue;
                String texto = cabecera.path("leyenda").asText("").trim();
                if (!texto.isBlank()) return texto;
            }
        } catch (Exception ex) {
            return "";
        }
        return "";
    }

    /** Marca diagonal que el SIN pide en la representacion grafica de una factura anulada. */
    private static final class MarcaAnulada extends PdfPageEventHelper {
        public void onEndPage(PdfWriter writer, Document document) {
            try {
                PdfContentByte lienzo = writer.getDirectContentUnder();
                lienzo.saveState();
                var transparencia = new PdfGState();
                transparencia.setFillOpacity(0.28f);
                lienzo.setGState(transparencia);
                lienzo.beginText();
                lienzo.setFontAndSize(BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.WINANSI, false), 78);
                lienzo.setColorFill(new Color(166, 42, 42));
                lienzo.showTextAligned(Element.ALIGN_CENTER, "ANULADA", 298, 430, 45);
                lienzo.endText();
                lienzo.restoreState();
            } catch (Exception ex) {
                throw new IllegalStateException("No se pudo marcar el PDF como anulado", ex);
            }
        }
    }
}
