package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CufdFeelTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void leeElCufdVigenteDeLaLista() {
        var respuesta = CufdFeel.interpretar("""
                {"respuesta":{"codRespuesta":"0","txtRespuesta":"Exito"},"list":[
                  {"nitEmpresa":"1028421024","sucursal":0,"pos":0,"cufd":"ABC","codigoControl":"CTRL",
                   "fechaInicio":"2026-12-22","fechaFin":"2026-12-23","fueraLinea":false}
                ]}
                """, json);
        assertThat(respuesta.codRespuesta()).isEqualTo("0");
        assertThat(respuesta.filas()).hasSize(1);
        assertThat(respuesta.filas().get(0).cufd()).isEqualTo("ABC");
        assertThat(respuesta.filas().get(0).codigoControl()).isEqualTo("CTRL");
        assertThat(respuesta.filas().get(0).fueraLinea()).isFalse();
    }

    @Test
    void leeElCufdCuandoFeelLoDevuelveEnLista() {
        var respuesta = CufdFeel.interpretar("""
                {"respuesta":{"codRespuesta":0,"txtRespuesta":"Exito"},"fueraLinea":null,"lista":[
                  {"nitEmpresa":"1028421024","sucursal":59,"pos":0,"cufd":"CUFD-VENTURA",
                   "codigoControl":"8B68860C597BF74","fueraLinea":true,
                   "fechaInicio":"20261222000003180","fechaFin":"20261223000003180"}
                ]}
                """, json);
        assertThat(respuesta.codRespuesta()).isEqualTo("0");
        assertThat(respuesta.txtRespuesta()).isEqualTo("Exito");
        assertThat(respuesta.filas()).hasSize(1);
        assertThat(respuesta.filas().get(0).cufd()).isEqualTo("CUFD-VENTURA");
        assertThat(respuesta.filas().get(0).codigoControl()).isEqualTo("8B68860C597BF74");
        assertThat(respuesta.filas().get(0).sucursal()).isEqualTo(59);
        assertThat(respuesta.filas().get(0).pos()).isEqualTo(0);
        assertThat(respuesta.filas().get(0).fueraLinea()).isTrue();
        assertThat(respuesta.filas().get(0).fechaInicio()).isEqualTo("20261222000003180");
    }

    @Test
    void leeLaRenovacionYElMensajeDeErrorDelCufd() {
        var respuesta = CufdFeel.interpretar("""
                {"respuesta":{"codRespuesta":"0","txtRespuesta":"Exito"},"cufdList":[
                  {"codigoSistema":"71DA","sucursal":0,"pos":0,"cufdError":true,
                   "cufdMensaje":"CUIS no vigente","cufd":"","codigoControl":""}
                ]}
                """, json);
        assertThat(respuesta.filas()).hasSize(1);
        assertThat(respuesta.filas().get(0).cufdError()).isTrue();
        assertThat(respuesta.filas().get(0).cufdMensaje()).isEqualTo("CUIS no vigente");
    }

    @Test
    void rechazaCuandoFeelNoDevuelveJson() {
        assertThatThrownBy(() -> CufdFeel.interpretar("no-json", json))
                .isInstanceOf(CufdFeel.CufdNoDisponible.class)
                .hasMessageContaining("no es JSON");
    }
}
