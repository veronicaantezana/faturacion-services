package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.bga.facturacion_services.facturacion.application.ProveedorFacturacion;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.infrastructure.provider.feel.ArmadorSobreFeel;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import org.springframework.web.client.RestClientException;

public final class FeelAdapter implements ProveedorFacturacion {
    private final ObjectMapper json;
    private final FeelClienteHttp cliente;
    private final ArmadorSobreFeel armador;
    private final String codigoSistemaOrigen;
    private final int codigoTipoFactura;
    private final boolean sincrono;

    public FeelAdapter(ObjectMapper json, FeelClienteHttp cliente, ArmadorSobreFeel armador,
                       String codigoSistemaOrigen, int codigoTipoFactura, boolean sincrono) {
        this.json = json;
        this.cliente = cliente;
        this.armador = armador;
        this.codigoSistemaOrigen = codigoSistemaOrigen;
        this.codigoTipoFactura = codigoTipoFactura;
        this.sincrono = sincrono;
    }

    static final String NIT_NO_REGISTRADO =
            "Este NIT no está registrado en el padrón del SIN. Corrija el número o marque la excepción tributaria.";

    static String mensajeRechazo(String textoFeel, String tipoDocumento) {
        String texto = textoFeel == null ? "" : textoFeel;
        if (texto.toUpperCase(Locale.ROOT).contains("NIT INEXISTENTE")) return NIT_NO_REGISTRADO;
        return "No se envió a FEEL: " + texto
                + " Valor enviado en codigoTipoDocumentoIdentidad: " + tipoDocumento;
    }

    public String codigo() { return "feel"; }
    public boolean simulado() { return false; }

    public ResultadoEmision emitir(Factura factura) {
        return enviarDocumento(jsonSolicitud(factura), factura.cliente().codigoDocumentoFeel(), false);
    }

    public String jsonSolicitud(Factura factura) {
        String sistema = factura.emisor().codigoSistema();
        if (sistema == null || sistema.isBlank()) sistema = codigoSistemaOrigen;
        var documento = armador.armar(factura, sistema, codigoTipoFactura, sincrono);
        try { return json.writeValueAsString(documento); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("No se pudo armar el documento FEEL", ex); }
    }

    public ResultadoEmision enviarJson(String jsonEnvio) {
        return enviarDocumento(jsonEnvio, tipoDocumento(jsonEnvio), true);
    }

    private ResultadoEmision enviarDocumento(String solicitud, String tipoDocumento, boolean jsonCrudo) {
        try {
            var respuesta = jsonCrudo ? cliente.enviarJson(solicitud) : cliente.enviar(json.readValue(solicitud, Object.class));
            var estado = respuesta.fueraLinea() ? ResultadoEmision.Estado.CONTINGENCIA : ResultadoEmision.Estado.ACEPTADA;
            String mensaje = respuesta.mensaje();
            if (respuesta.cuf().isBlank()) {
                mensaje = sincrono
                        ? "FEEL respondió, pero no devolvió el CUF."
                        : "FEEL recibió la factura en modo asíncrono y no devolvió el CUF en esta respuesta.";
            }
            return new ResultadoEmision(estado, codigo(), false, respuesta.idDocFiscalFeel(), mensaje,
                    "application/json", solicitud, respuesta.cuf(), respuesta.cufd(), respuesta.cuerpo());
        } catch (FeelClienteHttp.FeelRechazoException ex) {
            return new ResultadoEmision(ResultadoEmision.Estado.RECHAZADA, codigo(), false, null,
                    mensajeRechazo(ex.getMessage(), tipoDocumento),
                    "application/json", solicitud, null, null, ex.cuerpo());
        } catch (RestClientException ex) {
            String motivo = ex.getMessage() == null || ex.getMessage().isBlank()
                    ? "No hubo respuesta de FEEL" : ex.getMessage();
            return new ResultadoEmision(ResultadoEmision.Estado.PENDIENTE_CONFIRMACION, codigo(), false, null,
                    "No se envió a FEEL: " + motivo,
                    "application/json", solicitud, null, null, null);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("No se pudo leer el JSON de envio a FEEL", ex);
        }
    }

    private String tipoDocumento(String jsonEnvio) {
        try {
            var raiz = json.readTree(jsonEnvio);
            for (var documento : raiz) {
                var cabecera = documento.path("cabecera");
                if (cabecera.isMissingNode()) continue;
                String tipo = cabecera.path("codigoTipoDocumentoIdentidad").asText("");
                if (!tipo.isBlank()) return tipo;
            }
        } catch (Exception ignored) {
            return "";
        }
        return "";
    }
}
