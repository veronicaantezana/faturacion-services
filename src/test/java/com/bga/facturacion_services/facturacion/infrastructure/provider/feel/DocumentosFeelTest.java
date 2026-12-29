package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.application.feel.RegistroDocumentosFeel;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.domain.FeelMetadata;
import com.bga.facturacion_services.facturacion.domain.NotaMonedaExtranjera;
import com.bga.facturacion_services.facturacion.domain.SolicitudFactura;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentosFeelTest {
    @Test
    void compraVentaUsaFacturaCompraVenta() throws Exception {
        var factura = facturaSector1();
        var armador = new ArmadorSobreFeel(new RegistroDocumentosFeel(
                List.of(new FeelCompraVentaDocumento(), new FeelNotaMonedaExtranjeraDocumento())));
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(
                armador.armar(factura, "SIST", 1, false)));
        assertThat(json.get("facturaCompraVenta").isNull()).isFalse();
        assertThat(json.get("notaMonedaExtranjera").isNull()).isTrue();
        assertThat(json.get("codigoTipoFactura").asInt()).isEqualTo(1);
        assertThat(json.get("esLote").asBoolean()).isFalse();
        assertThat(json.get("idLoteERP").asText()).isEqualTo("0");
        assertThat(json.get("ultFacturaLote").asBoolean()).isFalse();
    }

    @Test
    void compraVentaDeLoteMarcaLaUltimaFactura() throws Exception {
        var solicitud = new SolicitudFactura("COMPRA_VENTA", new Factura.Cliente(1, "123", null, "Cliente"),
                1, "admin", List.of(new Factura.Item("P1", "99100", "620000", "Producto", 58,
                BigDecimal.ONE, BigDecimal.TEN, null)), null,
                null, null, null, null, null, null, null, null, null, 1,
                FeelMetadata.compraVenta().conLote(true, "LOTE-100", true),
                null, "123", "EMPRESA", "La Paz", "Dir", null, null, null);
        var factura = new com.bga.facturacion_services.facturacion.domain.CompraVenta().construir(
                UUID.randomUUID(), 2, OffsetDateTime.parse("2026-11-05T12:00:00-04:00"),
                new Factura.Emisor("123", "EMPRESA", "La Paz", "Dir", 0, 0), solicitud);
        var armador = new ArmadorSobreFeel(new RegistroDocumentosFeel(
                List.of(new FeelCompraVentaDocumento(), new FeelNotaMonedaExtranjeraDocumento())));
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(
                armador.armar(factura, "SIST", 1, false)));
        assertThat(json.get("esLote").asBoolean()).isTrue();
        assertThat(json.get("idLoteERP").asText()).isEqualTo("LOTE-100");
        assertThat(json.get("ultFacturaLote").asBoolean()).isTrue();
        assertThat(json.get("contingencia").asBoolean()).isFalse();
    }

    @Test
    void monedaExtranjeraUsaNotaMonedaExtranjeraComoEnFeel() throws Exception {
        var solicitud = new SolicitudFactura("NOTA_MONEDA_EXTRANJERA",
                new Factura.Cliente(1, "3530204", "", "AGUIRRE,VERONICA"), 7, "WCA",
                List.of(new Factura.Item("1003962", "1003962", null, "COMPRA ME", 58,
                        new BigDecimal("8420"), new BigDecimal("12.80618"), null)),
                null, 0, 0, null, null, 2, new BigDecimal("12.80618"), null, 1, null, 9,
                FeelMetadata.notaMonedaExtranjera("19120709", true, "523842",
                        new BigDecimal("0.4"), 2, new BigDecimal("13.20225"), "1112"),
                BigDecimal.ZERO.setScale(2), "1028421024", "BANCO GANADERO S.A.", "SANTA CRUZ", "Dir", null, null, null);
        var factura = new NotaMonedaExtranjera().construir(UUID.randomUUID(), 99,
                OffsetDateTime.parse("2026-10-22T10:10:10.153-04:00"),
                new Factura.Emisor("1028421024", "BANCO GANADERO S.A.", "SANTA CRUZ", "Dir", 0, 0), solicitud);
        var armador = new ArmadorSobreFeel(new RegistroDocumentosFeel(
                List.of(new FeelCompraVentaDocumento(), new FeelNotaMonedaExtranjeraDocumento())));
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(
                armador.armar(factura, "SIST", 1, false)));
        var nombres = new java.util.ArrayList<String>();
        json.get("notaMonedaExtranjera").get("cabecera").fieldNames().forEachRemaining(nombres::add);
        assertThat(nombres).startsWith("nitEmisor", "razonSocialEmisor", "municipio", "telefono");
        assertThat(json.get("notaMonedaExtranjera").get("cabecera").get("municipio").asText()).isEqualTo("SANTA CRUZ");
        assertThat(json.get("notaMonedaExtranjera").get("cabecera").get("codigoDocumentoSector").asInt()).isEqualTo(9);
        assertThat(json.get("notaMonedaExtranjera").get("cabecera").get("codigoTipoDocumentoIdentidad").asText()).isEqualTo("CI");
        assertThat(json.get("notaMonedaExtranjera").get("cabecera").get("codigoMoneda").asText()).isEqualTo("1112");
        assertThat(json.get("facturaCompraVenta").isNull()).isTrue();
        assertThat(json.get("idDocFiscalERP").asText()).isEqualTo("19120709");
        assertThat(json.get("esLote").asBoolean()).isTrue();
        assertThat(json.get("codigoTipoFactura").asInt()).isEqualTo(2);
    }

    @Test
    void entidadFinancieraUsaSuClaveYElArrendamiento() throws Exception {
        var solicitud = new SolicitudFactura("ENTIDAD_FINANCIERA",
                new Factura.Cliente(1, "123", null, "Cliente"), 1, "admin",
                List.of(new Factura.Item("P1", "99100", "641100", "Comision", 58,
                        BigDecimal.ONE, new BigDecimal("100.00"), null)),
                null, null, null, null, null, 1, BigDecimal.ONE, null, null, null, 15,
                FeelMetadata.entidadFinanciera(new BigDecimal("25.00")),
                null, "123", "EMPRESA", "La Paz", "Dir", null, null, null);
        var factura = new com.bga.facturacion_services.facturacion.domain.EntidadFinanciera().construir(
                UUID.randomUUID(), 1, OffsetDateTime.parse("2026-11-05T12:00:00-04:00"),
                new Factura.Emisor("123", "EMPRESA", "La Paz", "Dir", 0, 0), solicitud);
        var armador = new ArmadorSobreFeel(new RegistroDocumentosFeel(List.of(
                new FeelCompraVentaDocumento(), new FeelNotaMonedaExtranjeraDocumento(),
                new FeelEntidadFinancieraDocumento())));
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(
                armador.armar(factura, "SIST", 1, false)));
        var cabecera = json.get("facturaEntidadFinanciera").get("cabecera");
        var nombres = new java.util.ArrayList<String>();
        cabecera.fieldNames().forEachRemaining(nombres::add);
        assertThat(nombres).containsSubsequence(
                "numeroTarjeta", "montoTotalArrendamientoFinanciero", "montoTotal", "montoTotalSujetoIva");
        assertThat(nombres).doesNotContain("montoGiftCard");
        assertThat(cabecera.get("montoTotalArrendamientoFinanciero").decimalValue()).isEqualByComparingTo("25.00");
        assertThat(cabecera.get("codigoDocumentoSector").asInt()).isEqualTo(15);
        assertThat(json.get("facturaCompraVenta").isNull()).isTrue();
        assertThat(json.get("codigoTipoFactura").asInt()).isEqualTo(1);
    }

    @Test
    void sectorEducativoUsaFacturaColegio() throws Exception {
        var solicitud = new SolicitudFactura("SECTOR_EDUCATIVO",
                new Factura.Cliente(1, "123", null, "Apoderado"), 1, "admin",
                List.of(new Factura.Item("P1", "99100", "850000", "Mensualidad", 57,
                        BigDecimal.ONE, new BigDecimal("100.00"), null)),
                null, null, null, null, null, 1, BigDecimal.ONE, null, null, null, 11,
                FeelMetadata.sectorEducativo("ANA PEREZ", "MARZO 2026").conLote(true, "LOTE-11", false),
                null, "123", "COLEGIO", "Santa Cruz", "Dir", null, null, null);
        var factura = new com.bga.facturacion_services.facturacion.domain.SectorEducativo().construir(
                UUID.randomUUID(), 4, OffsetDateTime.parse("2026-11-05T12:00:00-04:00"),
                new Factura.Emisor("123", "COLEGIO", "Santa Cruz", "Dir", 0, 0), solicitud);
        var armador = new ArmadorSobreFeel(new RegistroDocumentosFeel(List.of(
                new FeelCompraVentaDocumento(), new FeelSectorEducativoDocumento())));
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(
                armador.armar(factura, "SIST", 1, false)));
        var cabecera = json.get("facturaColegio").get("cabecera");
        var nombres = new java.util.ArrayList<String>();
        cabecera.fieldNames().forEachRemaining(nombres::add);
        assertThat(nombres).containsSubsequence(
                "codigoCliente", "nombreEstudiante", "periodoFacturado", "codigoMetodoPago", "numeroTarjeta", "montoTotal");
        assertThat(cabecera.get("nombreEstudiante").asText()).isEqualTo("ANA PEREZ");
        assertThat(cabecera.get("periodoFacturado").asText()).isEqualTo("MARZO 2026");
        assertThat(cabecera.get("codigoDocumentoSector").asInt()).isEqualTo(11);
        assertThat(json.get("facturaCompraVenta").isNull()).isTrue();
        assertThat(json.get("codigoTipoFactura").asInt()).isEqualTo(1);
        assertThat(json.get("esLote").asBoolean()).isTrue();
        assertThat(json.get("idLoteERP").asText()).isEqualTo("LOTE-11");
        assertThat(json.get("ultFacturaLote").asBoolean()).isFalse();
    }

    @Test
    void notaCreditoDebitoReferenciaLaFacturaOriginal() throws Exception {
        var datos = new com.bga.facturacion_services.facturacion.domain.DatosNotaCredito(
                50L, "CUFORIGINAL", OffsetDateTime.parse("2026-10-01T08:00:00-04:00"),
                new BigDecimal("100.00"), null, null, null);
        var solicitud = new SolicitudFactura("NOTA_CREDITO_DEBITO",
                new Factura.Cliente(1, "123", null, "Cliente"), 0, "admin",
                List.of(new Factura.Item("P1", "99100", "641100", "Devolucion", 58,
                        BigDecimal.ONE, new BigDecimal("80.00"), null)),
                null, null, null, null, null, null, null, null, null, null, 24,
                FeelMetadata.notaCreditoDebito(datos),
                null, "123", "EMPRESA", "La Paz", "Dir", null, null, null);
        var factura = new com.bga.facturacion_services.facturacion.domain.NotaCreditoDebito().construir(
                UUID.randomUUID(), 8, OffsetDateTime.parse("2026-11-05T12:00:00-04:00"),
                new Factura.Emisor("123", "EMPRESA", "La Paz", "Dir", 0, 0), solicitud);
        var armador = new ArmadorSobreFeel(new RegistroDocumentosFeel(List.of(
                new FeelCompraVentaDocumento(), new FeelNotaCreditoDebitoDocumento())));
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(
                armador.armar(factura, "SIST", 1, false)));
        var cabecera = json.get("notaCreditoDebito").get("cabecera");
        assertThat(cabecera.get("numeroNotaCreditoDebito").asInt()).isEqualTo(8);
        assertThat(cabecera.get("numeroFactura").asInt()).isEqualTo(50);
        assertThat(cabecera.get("numeroAutorizacionCuf").asText()).isEqualTo("CUFORIGINAL");
        assertThat(cabecera.get("montoTotalDevuelto").decimalValue()).isEqualByComparingTo("80.00");
        assertThat(cabecera.get("montoEfectivoCreditoDebito").decimalValue()).isEqualByComparingTo("10.40");
        assertThat(cabecera.get("codigoDocumentoSector").asInt()).isEqualTo(24);
        assertThat(cabecera.has("codigoMetodoPago")).isFalse();
        var detalle = json.get("notaCreditoDebito").get("detalle");
        assertThat(detalle).hasSize(2);
        assertThat(detalle.get(0).get("codigoDetalleTransaccion").asInt()).isEqualTo(1);
        assertThat(detalle.get(0).get("subTotal").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(detalle.get(1).get("codigoDetalleTransaccion").asInt()).isEqualTo(2);
        assertThat(detalle.get(1).get("subTotal").decimalValue()).isEqualByComparingTo("80.00");
        assertThat(json.get("codigoTipoFactura").asInt()).isEqualTo(3);
        assertThat(json.get("facturaCompraVenta").isNull()).isTrue();
    }

    private Factura facturaSector1() {
        var solicitud = new SolicitudFactura("COMPRA_VENTA", new Factura.Cliente(1, "123", null, "Cliente"),
                1, "admin", List.of(new Factura.Item("P1", "99100", "620000", "Producto", 58,
                BigDecimal.ONE, BigDecimal.TEN, null)), null,
                null, null, null, null, null, null, null, null, null, 1,
                FeelMetadata.compraVenta(), null, "123", "EMPRESA", "La Paz", "Dir", null, null, null);
        return new com.bga.facturacion_services.facturacion.domain.CompraVenta().construir(
                UUID.randomUUID(), 1, OffsetDateTime.parse("2026-11-05T12:00:00-04:00"),
                new Factura.Emisor("123", "EMPRESA", "La Paz", "Dir", 0, 0), solicitud);
    }
}
