package com.bga.facturacion_services.facturacion.infrastructure.provider.feel;

import com.bga.facturacion_services.facturacion.application.feel.RegistroDocumentosFeel;
import com.bga.facturacion_services.facturacion.domain.CompraVenta;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.domain.FeelMetadata;
import com.bga.facturacion_services.facturacion.domain.SolicitudFactura;
import com.bga.facturacion_services.facturacion.infrastructure.rest.EmitirCompraVentaRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cubre el sobre y las validaciones de contingencia, aparte de DocumentosFeelTest. */
class ContingenciaFeelTest {
    @Test
    void compraVentaDeContingenciaMarcaElEvento() throws Exception {
        var fecha = OffsetDateTime.parse("2026-11-05T12:00:00-04:00");
        var solicitud = new SolicitudFactura("COMPRA_VENTA", new Factura.Cliente(1, "123", null, "Cliente"),
                1, "admin", List.of(new Factura.Item("P1", "99100", "620000", "Producto", 58,
                BigDecimal.ONE, BigDecimal.TEN, null)), null,
                null, null, null, null, null, null, null, null, null, 1,
                FeelMetadata.compraVenta().conEvento("38726"),
                null, "123", "EMPRESA", "La Paz", "Dir", null, null, null);
        var factura = new CompraVenta().construir(UUID.randomUUID(), 2, fecha,
                new Factura.Emisor("123", "EMPRESA", "La Paz", "Dir", 0, 0), solicitud);
        var json = sobre(factura);

        assertThat(json.get("contingencia").asBoolean()).isTrue();
        assertThat(json.get("eventoId").asInt()).isEqualTo(38726);
        assertThat(json.get("fueraLinea").asBoolean()).isFalse();
        assertThat(json.get("esLote").asBoolean()).isFalse();
        assertThat(json.get("esPaquete").isNull()).isTrue();
        assertThat(json.get("codigoPaquete").isNull()).isTrue();
        assertThat(json.get("cantidadPaquete").isNull()).isTrue();
        assertThat(json.get("facturaCompraVenta").get("cabecera").get("fechaEmision").asText())
                .isEqualTo("20261105120000000");
    }

    @Test
    void contingenciaSinEventoSeRechaza() {
        assertThatThrownBy(() -> pedido(true, null, "2026-11-05T12:00:00", false).toDomain())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Falta el codigo del evento significativo");
    }

    @Test
    void contingenciaSinFechaSeRechaza() {
        assertThatThrownBy(() -> pedido(true, "38726", null, false).toDomain())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Falta la fecha de emision dentro del evento");
    }

    @Test
    void loteYContingenciaNoVanJuntos() {
        assertThatThrownBy(() -> pedido(true, "38726", "2026-11-05T12:00:00", true).toDomain())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El lote masivo no se envia junto con un evento significativo");
    }

    @Test
    void elPedidoDeContingenciaConservaElEventoYLaFecha() {
        var solicitud = pedido(true, "38726", "2026-11-05T12:00", false).toDomain();
        assertThat(solicitud.feel().esLote()).isFalse();
        assertThat(solicitud.feel().eventoId()).isEqualTo("38726");
        assertThat(solicitud.fechaContingencia()).isEqualTo(OffsetDateTime.parse("2026-11-05T12:00:00-04:00"));
    }

    private JsonNode sobre(Factura factura) throws Exception {
        var armador = new ArmadorSobreFeel(new RegistroDocumentosFeel(List.of(new FeelCompraVentaDocumento())));
        return new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(
                armador.armar(factura, "SIST", 1, false)));
    }

    private EmitirCompraVentaRequest pedido(boolean contingencia, String evento, String fecha, boolean lote) {
        return new EmitirCompraVentaRequest(
                0, 0, 1, "123", null, "Cliente", null, 1, null, 1, BigDecimal.ONE,
                null, null, null, null, "web", 1,
                List.of(new EmitirCompraVentaRequest.ItemCompraVenta(
                        "P1", "Producto", "620000", 99100L, 58, null,
                        BigDecimal.ONE, BigDecimal.TEN, null, null, null)),
                null, lote, lote ? "LOTE-100" : null, lote, null, null, null, null, null,
                null, null, null, null, null, null, null, 1L, "123", "EMPRESA", "La Paz", "Dir", null,
                contingencia, evento, fecha, false);
    }

    @Test
    void elPedidoDeLoteConservaElIdentificadorYElCierre() {
        var solicitud = pedido(false, null, null, true).toDomain();
        assertThat(solicitud.feel().esLote()).isTrue();
        assertThat(solicitud.feel().idLoteErp()).isEqualTo("LOTE-100");
        assertThat(solicitud.feel().ultFacturaLote()).isTrue();
        assertThat(solicitud.envioPaquete()).isFalse();
    }

    @Test
    void envioPorPaqueteSinContingenciaSeRechaza() {
        assertThatThrownBy(() -> pedido(false, null, null, false, true).toDomain())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El envio por paquete solo aplica a un evento significativo");
    }

    @Test
    void elPedidoDePaqueteConservaElEventoYLaMarca() {
        var solicitud = pedido(true, "38726", "2026-11-05T12:00", false, true).toDomain();
        assertThat(solicitud.envioPaquete()).isTrue();
        assertThat(solicitud.feel().envioPaquete()).isTrue();
        assertThat(solicitud.feel().eventoId()).isEqualTo("38726");
    }

    private EmitirCompraVentaRequest pedido(boolean contingencia, String evento, String fecha, boolean lote,
                                            boolean paquete) {
        return new EmitirCompraVentaRequest(
                0, 0, 1, "123", null, "Cliente", null, 1, null, 1, BigDecimal.ONE,
                null, null, null, null, "web", 1,
                List.of(new EmitirCompraVentaRequest.ItemCompraVenta(
                        "P1", "Producto", "620000", 99100L, 58, null,
                        BigDecimal.ONE, BigDecimal.TEN, null, null, null)),
                null, lote, lote ? "LOTE-100" : null, lote, null, null, null, null, null,
                null, null, null, null, null, null, null, 1L, "123", "EMPRESA", "La Paz", "Dir", null,
                contingencia, evento, fecha, paquete);
    }
}
