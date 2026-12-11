package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.bga.facturacion_services.facturacion.infrastructure.persistence.AnulacionFacturaOracle;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnulacionFeelDatosTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void tomaElIdentificadorYElNumeroGuardadosEnElEnvio() {
        String envio = """
                {"idDocFiscalERP":"100","facturaCompraVenta":{"cabecera":{"numeroFactura":"100"}}}
                """;
        assertThat(AnulacionFeelDatos.idDocFiscalErp(envio, json)).isEqualTo("100");
        assertThat(AnulacionFeelDatos.numeroFactura(0, envio, json)).isEqualTo("100");
        assertThat(AnulacionFeelDatos.numeroFactura(16857, envio, json)).isEqualTo("16857");
    }

    @Test
    void laNotaUsaSuPropioNumero() {
        String envio = """
                {"idDocFiscalERP":"24","notaCreditoDebito":{"cabecera":{"numeroNotaCreditoDebito":"7"}}}
                """;
        assertThat(AnulacionFeelDatos.numeroFactura(0, envio, json)).isEqualTo("7");
    }

    @Test
    void rechazaLaRespuestaDeFeelDistintaDeCero() {
        assertThat(AnulacionFacturaOracle.interpretar("{\"respuesta\":{\"codRespuesta\":\"0\",\"txtRespuesta\":\"Exito\"}}"))
                .isEqualTo("Exito");
        assertThatThrownBy(() -> AnulacionFacturaOracle.interpretar(
                "{\"respuesta\":{\"codRespuesta\":\"1\",\"txtRespuesta\":\"fuera de plazo\"}}"))
                .isInstanceOf(FeelClienteHttp.FeelRechazoException.class)
                .hasMessageContaining("fuera de plazo");
    }

    @Test
    void laReversionSoloAcepta907() {
        String aceptada = """
                {"header":{"codRespuesta":"0","txtRespuesta":"Exito"},"resultCore":{"codigoRecepcion":"907","descripcion":"Reversion Anulada Conforme"}}
                """;
        assertThat(AnulacionFacturaOracle.interpretarReversion(aceptada)).contains("Conforme");
        assertThat(AnulacionFacturaOracle.interpretarReversion(
                "{\"respuesta\":{\"codRespuesta\":\"0\",\"txtRespuesta\":\"REVERSION DE ANULACION CONFIRMADA\"}}"))
                .contains("CONFIRMADA");
        assertThatThrownBy(() -> AnulacionFacturaOracle.interpretarReversion(
                "{\"header\":{\"codRespuesta\":\"0\"},\"resultCore\":{\"codigoRecepcion\":\"908\",\"descripcion\":\"Recepcion Validada\"}}"))
                .isInstanceOf(FeelClienteHttp.FeelRechazoException.class)
                .hasMessageContaining("Recepcion Validada");
        assertThatThrownBy(() -> AnulacionFacturaOracle.interpretarReversion(
                "{\"header\":{\"codRespuesta\":\"0\"},\"resultCore\":{\"codigoRecepcion\":\"981\",\"descripcion\":\"no disponible\"}}"))
                .isInstanceOf(FeelClienteHttp.FeelRechazoException.class)
                .hasMessageContaining("no disponible");
    }
}
