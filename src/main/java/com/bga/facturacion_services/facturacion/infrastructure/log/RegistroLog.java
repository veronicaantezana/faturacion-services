package com.bga.facturacion_services.facturacion.infrastructure.log;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.Marker;
import org.slf4j.MarkerFactory;
import org.slf4j.MDC;

/** Funciones comunes de log: correlacion, nivel CRITICAL, operaciones y codigos de error. */
public final class RegistroLog {
    public static final String CORRELACION = "correlationId";
    static final Marker CRITICO = MarkerFactory.getMarker("CRITICAL");
    static final Marker ARRANQUE = MarkerFactory.getMarker("ARRANQUE");
    /** Eventos fuera de una peticion o de un ciclo, como el arranque y el apagado. */
    static final String CORRELACION_PROCESO = UUID.randomUUID().toString();

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern ORACLE = Pattern.compile("\\b(?:ORA|PLS|TNS)-\\d{4,5}\\b");
    private static final Pattern SQLCODE = Pattern.compile("^-(\\d{1,5})(?:\\s|$)");
    private static final Pattern NEGOCIO = Pattern.compile("^((?:WEB|TER|COD|ERR|DFT|FAC)[A-Z_]*\\d{2,6})(?:\\s|$)");
    private static final Pattern HTTP = Pattern.compile("FEEL (?:respondi[oó]|no pudo verificar la factura:) ([1-5]\\d{2})\\b");
    private static final Pattern CODIGO_CORTO = Pattern.compile("-?[A-Za-z0-9_.-]{1,12}");

    private RegistroLog() {}

    public static String iniciarCorrelacion() {
        String id = UUID.randomUUID().toString();
        MDC.put(CORRELACION, id);
        return id;
    }

    public static void cerrarCorrelacion() {
        MDC.remove(CORRELACION);
    }

    /** Ejecuta un ciclo de worker con su propio identificador de correlacion. */
    public static void ciclo(Runnable tarea) {
        iniciarCorrelacion();
        try { tarea.run(); }
        finally { cerrarCorrelacion(); }
    }

    public static void arranque(Logger log, String mensaje, Object... datos) {
        log.info(ARRANQUE, mensaje, datos);
    }

    public static void critico(Logger log, String mensaje, Throwable error) {
        log.error(CRITICO, mensaje, error);
    }

    /** Registra inicio y fin de una operacion. La excepcion sigue su curso sin cambios. */
    public static <T> T operacion(Logger log, String nombre, Supplier<T> accion, Function<T, Resultado> describir) {
        long inicio = System.nanoTime();
        log.info("INICIO {}", nombre);
        T valor;
        try {
            valor = accion.get();
        } catch (RuntimeException ex) {
            log.warn("FIN {} sin completar. Tipo {} Codigo {} Duracion {} ms",
                    nombre, ex.getClass().getSimpleName(), codigo(ex), duracion(inicio));
            throw ex;
        }
        Resultado resultado = describir.apply(valor);
        if (resultado.correcto()) log.info("FIN {} {} Duracion {} ms", nombre, resultado.detalle(), duracion(inicio));
        else log.warn("FIN {} {} Duracion {} ms", nombre, resultado.detalle(), duracion(inicio));
        return valor;
    }

    public record Resultado(boolean correcto, String detalle) {}

    private static long duracion(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000;
    }

    /** Codigo seguro de una excepcion, sin su texto libre. */
    public static String codigo(Throwable error) {
        Throwable actual = error;
        for (int i = 0; actual != null && i < 10; i++, actual = actual.getCause()) {
            String codigo = codigo(actual.getMessage());
            if (codigo != null) return codigo;
        }
        return "sin codigo";
    }

    static String codigo(String mensaje) {
        if (mensaje == null || mensaje.isBlank()) return null;
        String texto = mensaje.trim();
        Matcher m = ORACLE.matcher(texto);
        if (m.find()) return m.group();
        m = SQLCODE.matcher(texto);
        if (m.find()) return String.format("ORA-%05d", Integer.parseInt(m.group(1)));
        m = NEGOCIO.matcher(texto);
        if (m.find()) return m.group(1);
        m = HTTP.matcher(texto);
        if (m.find()) return "HTTP-" + m.group(1);
        return null;
    }

    /** Devuelve el valor solo si parece un codigo corto. */
    public static String codigoSeguro(String valor) {
        if (valor == null || valor.isBlank()) return "sin codigo";
        String texto = valor.trim();
        String conocido = codigo(texto);
        if (conocido != null) return conocido;
        return CODIGO_CORTO.matcher(texto).matches() ? texto : "sin codigo";
    }

    /** Codigo de respuesta de FEEL o de recepcion del SIN, tomado del JSON sin copiar su contenido. */
    public static String codigoFeel(String respuestaJson, String mensaje) {
        String http = codigo(mensaje);
        if (http != null && http.startsWith("HTTP-")) return http;
        if (respuestaJson == null || respuestaJson.isBlank()) return "sin codigo";
        try {
            JsonNode raiz = JSON.readTree(respuestaJson);
            String recepcion = raiz.path("proceso").path("codigoRecepcion").asText("").trim();
            if (recepcion.matches("\\d{1,6}") && !"0".equals(recepcion)) return recepcion;
            String respuesta = raiz.path("respuesta").path("codRespuesta").asText("").trim();
            return respuesta.matches("-?\\d{1,6}") ? respuesta : "sin codigo";
        } catch (Exception ex) {
            return "sin codigo";
        }
    }
}
