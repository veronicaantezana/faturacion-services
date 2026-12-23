package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Pide a FEEL el CUFD vigente o la renovación de un punto de venta. */
public final class CufdFeel {
    private final RestClient restClient;
    private final ObjectMapper json;
    private final String baseUrl;

    public CufdFeel(RestClient restClient, ObjectMapper json, String baseUrl) {
        this.restClient = restClient;
        this.json = json;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
    }

    public CufdFeelRespuesta obtener(String nitEmpresa, long sucursal, long pos) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("nitEmpresa", nitEmpresa);
        cuerpo.put("sucursal", sucursal);
        cuerpo.put("pos", pos);
        return interpretar(llamar("/ws-cufd/cd/cufd/obtener", cuerpo, "obtener el CUFD"), json);
    }

    public CufdFeelRespuesta renovar(String nitEmpresa, long sucursal, long pos, String codigoSistema) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("nitEmpresa", nitEmpresa);
        cuerpo.put("sucursal", sucursal);
        cuerpo.put("pos", pos);
        cuerpo.put("codigoSistema", codigoSistema);
        return interpretar(llamar("/ws-cufd/cd/cufd/renovarCufd", cuerpo, "renovar el CUFD"), json);
    }

    private String llamar(String ruta, Map<String, Object> cuerpo, String accion) {
        if (baseUrl.isEmpty()) throw new CufdNoDisponible("Falta configurar feel.base-url");
        String url = (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl) + ruta;
        try {
            String respuesta = restClient.post().uri(url).contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo).retrieve().body(String.class);
            if (respuesta == null || respuesta.isBlank())
                throw new CufdNoDisponible("FEEL no devolvio respuesta al " + accion);
            return respuesta;
        } catch (CufdNoDisponible ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            throw new CufdNoDisponible("FEEL respondio " + ex.getStatusCode().value() + " al " + accion);
        } catch (RestClientException ex) {
            throw new CufdNoDisponible("No se pudo " + accion + " en FEEL");
        }
    }

    static CufdFeelRespuesta interpretar(String cuerpo, ObjectMapper json) {
        JsonNode raiz;
        try {
            raiz = json.readTree(cuerpo);
        } catch (Exception ex) {
            throw new CufdNoDisponible("FEEL devolvio una respuesta de CUFD que no es JSON");
        }
        JsonNode respuesta = raiz.get("respuesta");
        String codigo = texto(respuesta == null ? raiz.get("codRespuesta") : respuesta.get("codRespuesta"));
        String detalle = texto(respuesta == null ? raiz.get("txtRespuesta") : respuesta.get("txtRespuesta"));
        List<CufdFeelFila> filas = new ArrayList<>();
        agregarFilas(filas, raiz.get("lista"));
        agregarFilas(filas, raiz.get("list"));
        agregarFilas(filas, raiz.get("cufdList"));
        if (filas.isEmpty() && (raiz.has("cufd") || raiz.has("codigoControl")))
            filas.add(fila(raiz));
        return new CufdFeelRespuesta(codigo, detalle, List.copyOf(filas));
    }

    private static void agregarFilas(List<CufdFeelFila> filas, JsonNode nodo) {
        if (nodo == null || nodo.isNull()) return;
        if (nodo.isArray()) {
            for (JsonNode item : nodo) filas.add(fila(item));
            return;
        }
        if (nodo.isObject()) filas.add(fila(nodo));
    }

    private static CufdFeelFila fila(JsonNode item) {
        return new CufdFeelFila(
                texto(item.get("nitEmpresa")),
                entero(item.get("sucursal")),
                entero(item.get("pos")),
                texto(item.get("cufd")),
                texto(item.get("codigoControl")),
                texto(item.get("fechaInicio")),
                texto(item.get("fechaFin")),
                bool(item.get("fueraLinea")),
                texto(item.get("codigoSistema")),
                texto(item.get("nombreCodigoSistema")),
                bool(item.get("cuisError")),
                texto(item.get("cuisMensaje")),
                texto(item.get("cuis")),
                bool(item.get("cufdError")),
                texto(item.get("cufdMensaje")));
    }

    private static String texto(JsonNode nodo) {
        if (nodo == null || nodo.isNull()) return "";
        return nodo.asText("").trim();
    }

    private static Integer entero(JsonNode nodo) {
        if (nodo == null || nodo.isNull() || nodo.asText("").isBlank()) return null;
        if (nodo.isNumber()) return nodo.intValue();
        try {
            return Integer.valueOf(nodo.asText("").trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Boolean bool(JsonNode nodo) {
        if (nodo == null || nodo.isNull()) return null;
        if (nodo.isBoolean()) return nodo.booleanValue();
        String valor = nodo.asText("").trim();
        if (valor.isEmpty()) return null;
        if ("true".equalsIgnoreCase(valor) || "1".equals(valor)) return true;
        if ("false".equalsIgnoreCase(valor) || "0".equals(valor)) return false;
        return null;
    }

    public record CufdFeelRespuesta(String codRespuesta, String txtRespuesta, List<CufdFeelFila> filas) {}

    public record CufdFeelFila(
            String nitEmpresa,
            Integer sucursal,
            Integer pos,
            String cufd,
            String codigoControl,
            String fechaInicio,
            String fechaFin,
            Boolean fueraLinea,
            String codigoSistema,
            String nombreCodigoSistema,
            Boolean cuisError,
            String cuisMensaje,
            String cuis,
            Boolean cufdError,
            String cufdMensaje) {}

    public static final class CufdNoDisponible extends RuntimeException {
        public CufdNoDisponible(String mensaje) { super(mensaje); }
    }
}
