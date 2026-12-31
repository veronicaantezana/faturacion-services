package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

/**
 * Lee la cabecera del JSON enviado a FEEL y de su respuesta guardada.
 * Completa los datos del PDF que el libro no guarda o guarda recortados.
 */
final class DatosGuardadosFeel {
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("uuuuMMddHHmmss")
            .withResolverStyle(ResolverStyle.STRICT);

    private final JsonNode enviado;
    private final JsonNode respuesta;

    DatosGuardadosFeel(String jsonEnvio, String jsonRespuesta) {
        this.enviado = cabecera(leer(jsonEnvio));
        JsonNode raiz = leer(jsonRespuesta);
        // Una respuesta de rechazo no aporta datos fiscales.
        this.respuesta = "0".equals(texto(raiz.path("respuesta"), "codRespuesta"))
                ? cabecera(raiz) : MissingNode.getInstance();
    }

    /** Valor del documento enviado; si falta, el que devolvio FEEL. */
    String dato(String campo) {
        String valor = texto(enviado, campo);
        return valor.isEmpty() ? texto(respuesta, campo) : valor;
    }

    /** Valor que devolvio FEEL; si falta, el del documento enviado. */
    String oficial(String campo) {
        String valor = texto(respuesta, campo);
        return valor.isEmpty() ? texto(enviado, campo) : valor;
    }

    BigDecimal monto(String campo, BigDecimal respaldo) {
        String valor = dato(campo);
        if (valor.isEmpty()) return respaldo == null ? BigDecimal.ZERO : respaldo;
        try {
            BigDecimal monto = new BigDecimal(valor);
            return monto.signum() < 0 ? BigDecimal.ZERO : monto;
        } catch (NumberFormatException ex) {
            return respaldo == null ? BigDecimal.ZERO : respaldo;
        }
    }

    OffsetDateTime fechaEmision(OffsetDateTime respaldo) {
        OffsetDateTime fecha = fecha(texto(respuesta, "fechaEmision"));
        if (fecha == null) fecha = fecha(texto(enviado, "fechaEmision"));
        return fecha == null ? respaldo : fecha;
    }

    /** Numero que asigno FEEL. En una nota, numeroFactura es el de la factura original. */
    long numeroOficial(int sector, long respaldo) {
        String valor = texto(respuesta, sector == 24 ? "numeroNotaCreditoDebito" : "numeroFactura");
        return valor.matches("[1-9]\\d{0,17}") ? Long.parseLong(valor) : respaldo;
    }

    String leyenda() {
        return texto(respuesta, "leyenda");
    }

    private static OffsetDateTime fecha(String valor) {
        if (!valor.matches("\\d{14}(\\d{3})?")) return null;
        try {
            return LocalDateTime.parse(valor.substring(0, 14), FECHA).atOffset(ZoneOffset.ofHours(-4));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static JsonNode leer(String cuerpo) {
        if (cuerpo == null || cuerpo.isBlank()) return MissingNode.getInstance();
        try {
            JsonNode raiz = JSON.readTree(cuerpo);
            return raiz == null ? MissingNode.getInstance() : raiz;
        } catch (Exception ex) {
            return MissingNode.getInstance();
        }
    }

    private static JsonNode cabecera(JsonNode raiz) {
        for (JsonNode documento : raiz) {
            JsonNode cabecera = documento.path("cabecera");
            if (cabecera.isObject()) return cabecera;
        }
        return MissingNode.getInstance();
    }

    private static String texto(JsonNode nodo, String campo) {
        JsonNode valor = nodo.get(campo);
        if (valor == null || valor.isNull() || !valor.isValueNode()) return "";
        return valor.asText("").trim();
    }
}
