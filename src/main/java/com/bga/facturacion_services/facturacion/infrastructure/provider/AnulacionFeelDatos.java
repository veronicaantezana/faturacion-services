package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Set;

/** Arma el cuerpo que FEEL ya usa en anularDocFiscal. El sector no cambia el cuerpo. */
public final class AnulacionFeelDatos {
    public static final Set<Integer> SECTORES = Set.of(1, 9, 11, 15, 24);
    private static final String RUTA = "ws-anular-docfiscal/cnl/docfiscal/anularSync";
    private static final String RUTA_REVERSION = "ws-anular-docfiscal/cnl/docfiscal/revertirAnular";

    private AnulacionFeelDatos() {}

    public static String ruta(String baseUrl) {
        return unir(baseUrl, RUTA);
    }

    public static String rutaReversion(String baseUrl) {
        return unir(baseUrl, RUTA_REVERSION);
    }

    private static String unir(String baseUrl, String ruta) {
        String base = baseUrl == null ? "" : baseUrl.trim();
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base + "/" + ruta;
    }

    public static String idDocFiscalErp(String jsonEnvio, ObjectMapper json) {
        JsonNode raiz = leer(jsonEnvio, json);
        return texto(raiz.get("idDocFiscalERP"));
    }

    /** Número que FEEL devolvió en la cabecera. Si no vino, queda el número local. */
    public static long numeroOficial(String jsonRespuesta, long numeroLocal) {
        String numero = numeroFactura(0, jsonRespuesta, new ObjectMapper());
        if (numero.isBlank()) return numeroLocal;
        try {
            long valor = Long.parseLong(numero);
            return valor > 0 ? valor : numeroLocal;
        } catch (NumberFormatException ex) {
            return numeroLocal;
        }
    }

    public static String numeroFactura(long numeroSin, String jsonEnvio, ObjectMapper json) {
        if (numeroSin > 0) return String.valueOf(numeroSin);
        JsonNode raiz = leer(jsonEnvio, json);
        var documentos = raiz.fields();
        while (documentos.hasNext()) {
            JsonNode cabecera = documentos.next().getValue().path("cabecera");
            if (!cabecera.isObject()) continue;
            String numero = primero(cabecera, "numeroNotaCreditoDebito", "numeroFactura");
            if (!numero.isBlank() && !"0".equals(numero)) return numero;
        }
        return "";
    }

    private static JsonNode leer(String cuerpo, ObjectMapper json) {
        try {
            return json.readTree(cuerpo == null || cuerpo.isBlank() ? "{}" : cuerpo);
        } catch (Exception ex) {
            return json.createObjectNode();
        }
    }

    private static String primero(JsonNode nodo, String... campos) {
        for (String campo : campos) {
            String valor = texto(nodo.get(campo));
            if (!valor.isBlank()) return valor;
        }
        return "";
    }

    private static String texto(JsonNode nodo) {
        if (nodo == null || nodo.isNull()) return "";
        return nodo.asText("").trim();
    }
}
