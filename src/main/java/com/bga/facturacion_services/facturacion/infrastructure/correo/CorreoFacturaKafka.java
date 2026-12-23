package com.bga.facturacion_services.facturacion.infrastructure.correo;

import com.bga.facturacion_services.facturacion.application.NotificacionCorreoFactura;
import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.infrastructure.pdf.FacturaPdf;
import com.bga.facturacion_services.facturacion.infrastructure.provider.AnulacionFeelDatos;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Publica el correo en Kafka. No habla con SMTP: el middleware del banco
 * lee el topic y lo entrega. Un fallo de Kafka no deshace la factura.
 */
public final class CorreoFacturaKafka implements NotificacionCorreoFactura {
    private static final Logger log = LoggerFactory.getLogger(CorreoFacturaKafka.class);
    private static final String CUERPO_EMISION = "<p>Estimado cliente, adjuntamos su factura.</p>";
    private static final String CUERPO_ANULACION = "<p>Estimado cliente, su factura fue anulada.</p>";
    private static final String ASUNTO_REVERSION = "Reversión de anulacion de factura";
    private static final String CUERPO_REVERSION =
            "<p>Estimado cliente, la anulacion de su factura fue revertida. La factura vuelve a ser válida.</p>";

    private final ObjectMapper json;
    private final boolean habilitado;
    private final String broker;
    private final String topic;
    private final String remitente;
    private final String canal;
    private final String asuntoEmision;
    private final String asuntoAnulacion;
    private final EstadoSinFiscal estadoSin;
    private volatile KafkaProducer<String, String> productor;

    public CorreoFacturaKafka(ObjectMapper json, boolean habilitado, String broker, String topic,
                              String remitente, String canal, String asuntoEmision, String asuntoAnulacion,
                              EstadoSinFiscal estadoSin) {
        this.json = json;
        this.habilitado = habilitado;
        this.broker = broker == null ? "" : broker.trim();
        this.topic = topic == null ? "" : topic.trim();
        this.remitente = remitente == null ? "" : remitente.trim();
        this.canal = canal == null || canal.isBlank() ? "2" : canal.trim();
        this.asuntoEmision = asuntoEmision == null || asuntoEmision.isBlank() ? "Factura Electrónica" : asuntoEmision.trim();
        this.asuntoAnulacion = asuntoAnulacion == null || asuntoAnulacion.isBlank()
                ? "Factura Electrónica anulada" : asuntoAnulacion.trim();
        this.estadoSin = estadoSin;
    }

    @Override
    public boolean facturaEmitida(RegistroFactura registro) {
        if (registro.emision().estado() != ResultadoEmision.Estado.ACEPTADA) return false;
        if (registro.emision().cuf() == null || registro.emision().cuf().isBlank()) return false;
        String codigo = codigoValidado(registro);
        if (!"908".equals(codigo)) {
            log.info("Correo no publicado: la factura {} tiene estado SIN {} y solo se envia con 908",
                    registro.factura().numero(), codigo == null ? "sin codigo" : codigo);
            return false;
        }
        return publicar(registro, asuntoEmision, CUERPO_EMISION);
    }

    @Override
    public boolean facturaAnulada(RegistroFactura registro) {
        String codigo = codigoAnulacion(registro);
        if (!"905".equals(codigo)) {
            log.info("Correo no publicado: la factura {} tiene estado SIN {} y solo se envia con 905",
                    registro.factura().numero(), codigo == null ? "sin codigo" : codigo);
            return false;
        }
        return publicar(registro, asuntoAnulacion, CUERPO_ANULACION);
    }

    @Override
    public boolean facturaRevertida(RegistroFactura registro) {
        if (registro.emision().cuf() == null || registro.emision().cuf().isBlank()) return false;
        String codigo = codigoAnulacion(registro);
        if (!"907".equals(codigo)) {
            log.info("Correo no publicado: la factura {} tiene estado SIN {} y solo se envia con 907",
                    registro.factura().numero(), codigo == null ? "sin codigo" : codigo);
            return false;
        }
        return publicar(registro, ASUNTO_REVERSION, CUERPO_REVERSION);
    }

    @Override
    public boolean reenviar(RegistroFactura registro) {
        if (registro.emision().cuf() == null || registro.emision().cuf().isBlank())
            throw new IllegalArgumentException("Esta factura no tiene CUF para enviar el correo");
        if (estadoSin == null)
            throw new IllegalArgumentException("No se pudo leer el estado SIN para enviar el correo");
        String codigo = estadoSin.leer(registro.emision().referencia(), idExterno(registro.emision().solicitud()));
        codigo = codigo == null ? "" : codigo.trim();
        String asunto;
        String cuerpo;
        if ("908".equals(codigo)) {
            asunto = asuntoEmision;
            cuerpo = CUERPO_EMISION;
        } else if ("905".equals(codigo)) {
            asunto = asuntoAnulacion;
            cuerpo = CUERPO_ANULACION;
        } else if ("907".equals(codigo)) {
            asunto = ASUNTO_REVERSION;
            cuerpo = CUERPO_REVERSION;
        } else {
            throw new IllegalArgumentException(codigo.isBlank()
                    ? "El SIN todavia no respondio. El correo se envia con 908, 905 o 907."
                    : "El correo se envia con 908, 905 o 907. El SIN respondio " + codigo);
        }
        if (!publicar(registro, asunto, cuerpo))
            throw new IllegalArgumentException("No se pudo publicar el correo. La factura tiene que tener correo del cliente.");
        return true;
    }

    private boolean publicar(RegistroFactura registro, String asunto, String html) {
        String destino = registro.factura().venta().correo();
        if (!habilitado || broker.isBlank() || topic.isBlank() || remitente.isBlank()) {
            log.info("Correo no publicado: falta broker, topic o remitente");
            return false;
        }
        if (destino == null || destino.isBlank()) {
            log.info("Correo no publicado: la factura {} no tiene correo del cliente", registro.factura().numero());
            return false;
        }
        long numero = AnulacionFeelDatos.numeroOficial(registro.emision().respuestaJson(), registro.factura().numero());
        try {
            byte[] pdf = FacturaPdf.generar(registro);
            Map<String, Object> mensaje = new LinkedHashMap<>();
            mensaje.put("from", remitente);
            mensaje.put("to", destino.trim());
            mensaje.put("cc", null);
            mensaje.put("bcc", null);
            mensaje.put("subject", asunto);
            mensaje.put("body", Base64.getEncoder().encodeToString(html.getBytes(StandardCharsets.UTF_8)));
            mensaje.put("channel", canal);
            mensaje.put("fileName", "factura-" + numero + ".pdf");
            mensaje.put("fileBase64", Base64.getEncoder().encodeToString(pdf));
            enviar(String.valueOf(numero), json.writeValueAsString(mensaje));
            log.info("Correo de la factura {} publicado en {}", numero, topic);
            return true;
        } catch (Exception ex) {
            log.warn("No se pudo publicar el correo de la factura {}: {}", numero, ex.getMessage());
            return false;
        }
    }

    private String codigoAnulacion(RegistroFactura registro) {
        if (estadoSin == null) return null;
        String leido = estadoSin.leer(registro.emision().referencia(), null);
        return leido == null ? null : leido.trim();
    }

    private String codigoValidado(RegistroFactura registro) {
        Integer recepcion = codigoRecepcion(registro.emision().respuestaJson());
        if (recepcion != null && recepcion != 0) return String.valueOf(recepcion);
        if (estadoSin == null) return null;
        String idFeel = registro.emision().referencia();
        String externo = idExterno(registro.emision().solicitud());
        for (int intento = 0; intento < 20; intento++) {
            String leido = estadoSin.leer(idFeel, externo);
            if (leido != null && !leido.isBlank()) return leido.trim();
            if (intento == 0)
                log.info("Correo en espera: la factura {} aun no tiene codigo del SIN", registro.factura().numero());
            try {
                Thread.sleep(3_000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    private Integer codigoRecepcion(String cuerpo) {
        JsonNode proceso = nodo(cuerpo, "proceso");
        if (proceso == null || proceso.path("codigoRecepcion").isMissingNode() || proceso.path("codigoRecepcion").isNull())
            return null;
        JsonNode codigo = proceso.get("codigoRecepcion");
        if (codigo.isNumber()) return codigo.intValue();
        String texto = codigo.asText("").trim();
        if (texto.isEmpty()) return null;
        try { return Integer.valueOf(texto); }
        catch (NumberFormatException ex) { return null; }
    }

    private String idExterno(String solicitud) {
        JsonNode raiz = nodo(solicitud, null);
        if (raiz == null) return null;
        String id = raiz.path("idDocFiscalERP").asText("").trim();
        return id.isEmpty() ? null : id;
    }

    private JsonNode nodo(String cuerpo, String campo) {
        if (cuerpo == null || cuerpo.isBlank()) return null;
        try {
            JsonNode raiz = json.readTree(cuerpo);
            return campo == null ? raiz : raiz.get(campo);
        } catch (Exception ex) {
            return null;
        }
    }

    private void enviar(String clave, String valor) {
        try {
            productor().send(new ProducerRecord<>(topic, clave, valor)).get();
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    private KafkaProducer<String, String> productor() {
        KafkaProducer<String, String> actual = productor;
        if (actual != null) return actual;
        synchronized (this) {
            if (productor == null) {
                Properties propiedades = new Properties();
                propiedades.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, broker);
                propiedades.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
                propiedades.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
                propiedades.put(ProducerConfig.ACKS_CONFIG, "1");
                propiedades.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, "3000");
                propiedades.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, "5000");
                propiedades.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, "8000");
                propiedades.put("security.protocol", "PLAINTEXT");
                productor = new KafkaProducer<>(propiedades);
            }
            return productor;
        }
    }
}
