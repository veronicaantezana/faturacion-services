package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Servicio 9 de FEEL: verifyUpdate. FEEL consulta el estado en el SIN y actualiza su registro. */
public final class FeelVerificarDocumento {
    private final RestClient restClient;
    private final ObjectMapper json;
    private final String baseUrl;

    public FeelVerificarDocumento(RestClient restClient, ObjectMapper json, String baseUrl) {
        this.restClient = restClient;
        this.json = json;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
    }

    public Resultado verificar(long nit, int sucursal, int puntoVenta, String cuf) {
        if (baseUrl.isEmpty())
            throw new IllegalArgumentException("Falta configurar feel.base-url con la URL de FEEL");
        if (cuf == null || cuf.isBlank())
            throw new IllegalArgumentException("Esta factura no tiene CUF para verificar el estado");
        String url = (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl)
                + "/ws-verify-docfiscal/vrf/docfiscal/verifyUpdate";
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("nit", nit);
        cuerpo.put("sucursal", sucursal);
        cuerpo.put("pos", puntoVenta);
        cuerpo.put("cuf", cuf.trim());
        String respuesta;
        try {
            respuesta = restClient.post().uri(url).contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo).retrieve().body(String.class);
        } catch (RestClientResponseException ex) {
            throw new IllegalArgumentException("FEEL no pudo verificar la factura: " + ex.getStatusCode().value());
        } catch (RestClientException ex) {
            throw new IllegalArgumentException("No hubo respuesta de FEEL al verificar la factura");
        }
        if (respuesta == null || respuesta.isBlank())
            throw new IllegalArgumentException("FEEL no devolvio el estado de la factura");
        return interpretar(respuesta);
    }

    private Resultado interpretar(String respuesta) {
        JsonNode raiz;
        try { raiz = json.readTree(respuesta); }
        catch (Exception ex) { throw new IllegalArgumentException("FEEL devolvio un contenido que no es JSON"); }
        JsonNode bloque = raiz.path("respuesta");
        String codigo = texto(bloque, "codRespuesta");
        String detalle = texto(bloque, "txtRespuesta");
        JsonNode proceso = raiz.path("proceso");
        String estado = texto(proceso, "codEstado");
        String recepcion = texto(proceso, "codigoRecepcion");
        boolean fueraLinea = proceso.path("fueraLinea").asBoolean(false)
                || "true".equalsIgnoreCase(texto(proceso, "fueraLinea"));
        return new Resultado(codigo, detalle, estado, recepcion, fueraLinea, aviso(codigo, estado, recepcion));
    }

    private static String aviso(String codigo, String estado, String recepcion) {
        if ("-1".equals(codigo))
            return "El SIN no completo la respuesta. La factura ya esta en FEEL. No la vuelvas a emitir.";
        if ("908".equals(recepcion))
            return "El SIN valido la recepcion. No se emite otra vez.";
        if ("902".equals(recepcion))
            return "El SIN rechazo la recepcion. No se emite otra vez el mismo identificador.";
        if ("905".equals(recepcion))
            return "El SIN confirmo la anulacion.";
        if ("907".equals(recepcion))
            return "El SIN confirmo la reversion de la anulacion.";
        if ("D1".equals(estado))
            return "FEEL la tiene recibida y el SIN todavia no devolvio codigo. No la vuelvas a emitir.";
        if ("D2".equals(estado))
            return "FEEL ya la envio a impuestos y todavia no hay codigo final. No la vuelvas a emitir.";
        if ("D11".equals(estado))
            return "FEEL la tiene lista para empaquetar. No la vuelvas a emitir.";
        if (recepcion.isBlank())
            return "FEEL no devolvio codigo del SIN. La factura ya esta registrada. No la vuelvas a emitir.";
        return "FEEL devolvio el codigo " + recepcion + ". No la vuelvas a emitir.";
    }

    private static String texto(JsonNode nodo, String campo) {
        JsonNode valor = nodo.path(campo);
        return valor.isMissingNode() || valor.isNull() ? "" : valor.asText("").trim();
    }

    public record Resultado(
            String codRespuesta,
            String txtRespuesta,
            String codEstado,
            String codigoRecepcion,
            boolean fueraLinea,
            String aviso) {
    }
}
