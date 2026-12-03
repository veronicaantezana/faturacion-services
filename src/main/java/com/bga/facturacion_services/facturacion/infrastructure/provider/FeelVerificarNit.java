package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.bga.facturacion_services.facturacion.application.VerificacionNit;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Servicio 17 de FEEL: ws-verify-nit. FEEL consulta el NIT del cliente en el SIN. */
public final class FeelVerificarNit implements VerificacionNit {
    private final RestClient restClient;
    private final ObjectMapper json;
    private final String baseUrl;

    public FeelVerificarNit(RestClient restClient, ObjectMapper json, String baseUrl) {
        this.restClient = restClient;
        this.json = json;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
    }

    public Resultado verificar(Consulta consulta) {
        String emisor = digitos(consulta.nitEmisor(), "El NIT del emisor");
        String cliente = digitos(consulta.nitCliente(), "El NIT del cliente");
        if (baseUrl.isEmpty())
            throw new IllegalStateException("Falta configurar feel.base-url");
        String url = (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl)
                + "/ws-verify-nit/vn/nit/verify";
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("nit", emisor);
        cuerpo.put("nitparavalidar", cliente);
        cuerpo.put("sucursal", consulta.sucursal());
        cuerpo.put("pos", consulta.puntoVenta());
        String respuesta;
        try {
            respuesta = restClient.post().uri(url).contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo).retrieve().body(String.class);
        } catch (RestClientResponseException ex) {
            throw new IllegalStateException("FEEL respondió " + ex.getStatusCode().value() + " al verificar el NIT");
        } catch (RestClientException ex) {
            throw new IllegalStateException("No se pudo consultar el NIT en FEEL");
        }
        return leer(respuesta);
    }

    private Resultado leer(String cuerpo) {
        JsonNode raiz;
        try {
            raiz = json.readTree(cuerpo == null ? "" : cuerpo);
        } catch (Exception ex) {
            throw new IllegalStateException("FEEL devolvió una verificación de NIT que no es JSON");
        }
        JsonNode cabecera = raiz.get("requestHeader");
        String codigo = texto(cabecera == null ? null : cabecera.get("codRespuesta"));
        if (!"0".equals(codigo)) {
            String detalle = texto(cabecera == null ? null : cabecera.get("txtRespuesta"));
            throw new IllegalStateException(detalle.isBlank() ? "FEEL no pudo verificar el NIT" : "FEEL: " + detalle);
        }
        JsonNode verificacion = raiz.get("respuestaVerificarNit");
        boolean activo = verificacion != null && verificacion.path("transaccion").asBoolean(false);
        if (activo) return new Resultado(true, "El NIT está registrado en el padrón del SIN.");
        return new Resultado(false, FeelAdapter.NIT_NO_REGISTRADO);
    }

    private static String digitos(String valor, String nombre) {
        String nit = valor == null ? "" : valor.trim();
        if (!nit.matches("\\d+") || nit.chars().allMatch(c -> c == '0'))
            throw new IllegalArgumentException(nombre + " tiene que ser numérico y distinto de cero.");
        return nit;
    }

    private static String texto(JsonNode nodo) {
        if (nodo == null || nodo.isNull()) return "";
        return nodo.asText("").trim();
    }
}
