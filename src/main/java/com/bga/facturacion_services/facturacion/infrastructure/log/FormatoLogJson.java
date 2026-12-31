package com.bga.facturacion_services.facturacion.infrastructure.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.StackTraceElementProxy;
import ch.qos.logback.core.LayoutBase;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Marker;
import org.springframework.boot.SpringBootVersion;

/** Escribe cada evento como una linea JSON con los campos del instructivo IN-SOP-TI-067. */
public class FormatoLogJson extends LayoutBase<ILoggingEvent> {
    static final String ZONA_POR_DEFECTO = "America/La_Paz";
    private static final String PAQUETE = "com.bga.facturacion_services.";
    private static final String AUXILIAR = RegistroLog.class.getName();
    private static final int MAX_LINEAS = 15;
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String RUNTIME = "Java " + Runtime.version().feature()
            + " / Spring Boot " + SpringBootVersion.getVersion();

    private String zonaHoraria = ZONA_POR_DEFECTO;
    private String componente = "facturacion-services";
    private DateTimeFormatter formato = formato(ZoneId.of(ZONA_POR_DEFECTO));

    public void setZonaHoraria(String zonaHoraria) { this.zonaHoraria = zonaHoraria; }
    public void setComponente(String componente) { this.componente = componente; }

    @Override
    public void start() {
        formato = formato(zona(zonaHoraria));
        super.start();
    }

    static ZoneId zona(String valor) {
        try { return ZoneId.of(valor == null || valor.isBlank() ? ZONA_POR_DEFECTO : valor.trim()); }
        catch (RuntimeException ex) { return ZoneId.of(ZONA_POR_DEFECTO); }
    }

    private static DateTimeFormatter formato(ZoneId zona) {
        return DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX").withZone(zona);
    }

    @Override
    public String doLayout(ILoggingEvent evento) {
        var datos = new LinkedHashMap<String, Object>();
        datos.put("Runtime", RUNTIME);
        datos.put("Message", EnmascaradorLog.limpiar(evento.getFormattedMessage()));
        datos.put("Method", metodo(evento));
        datos.put("StackTrace", traza(evento.getThrowableProxy()));

        var raiz = new LinkedHashMap<String, Object>();
        raiz.put("TimeStamp", formato.format(Instant.ofEpochMilli(evento.getTimeStamp())));
        raiz.put("Level", nivel(evento));
        raiz.put("CorrelationId", correlacion(evento));
        raiz.put("Component", componente);
        raiz.put("Data", datos);
        try {
            return JSON.writeValueAsString(raiz) + System.lineSeparator();
        } catch (JsonProcessingException ex) {
            return "{\"Level\":\"ERROR\",\"Data\":{\"Message\":\"No se pudo escribir el evento de log\"}}"
                    + System.lineSeparator();
        }
    }

    static boolean tieneMarca(ILoggingEvent evento, Marker marca) {
        List<Marker> marcas = evento.getMarkerList();
        if (marcas == null) return false;
        for (Marker m : marcas) if (m != null && m.contains(marca)) return true;
        return false;
    }

    private static String nivel(ILoggingEvent evento) {
        if (tieneMarca(evento, RegistroLog.CRITICO)) return "CRITICAL";
        return switch (evento.getLevel().toInt()) {
            case Level.ERROR_INT -> "ERROR";
            case Level.WARN_INT -> "WARNING";
            case Level.INFO_INT -> "INFO";
            default -> "DEBUG";
        };
    }

    private static String correlacion(ILoggingEvent evento) {
        Map<String, String> mdc = evento.getMDCPropertyMap();
        String id = mdc == null ? null : mdc.get(RegistroLog.CORRELACION);
        return id == null || id.isBlank() ? RegistroLog.CORRELACION_PROCESO : id;
    }

    private static String metodo(ILoggingEvent evento) {
        StackTraceElement[] llamadas = evento.getCallerData();
        if (llamadas != null) {
            for (StackTraceElement llamada : llamadas) {
                if (AUXILIAR.equals(llamada.getClassName())) continue;
                return nombre(llamada);
            }
        }
        return clase(evento.getLoggerName());
    }

    private static String nombre(StackTraceElement e) {
        String metodo = e.getMethodName();
        if (metodo.startsWith("lambda$")) {
            String[] partes = metodo.split("\\$");
            if (partes.length > 1) metodo = partes[1];
        }
        return clase(e.getClassName()) + "." + metodo;
    }

    private static String clase(String nombre) {
        if (nombre == null) return "";
        String simple = nombre.substring(nombre.lastIndexOf('.') + 1);
        int proxy = simple.indexOf("$$");
        return proxy > 0 ? simple.substring(0, proxy) : simple;
    }

    private static Map<String, Object> traza(IThrowableProxy error) {
        if (error == null) return null;
        String codigo = null;
        IThrowableProxy causa = error;
        IThrowableProxy actual = error;
        for (int i = 0; actual != null && i < 10; i++) {
            if (codigo == null) codigo = RegistroLog.codigo(actual.getMessage());
            causa = actual;
            actual = actual.getCause();
            if (actual != null && actual.isCyclic()) break;
        }
        var traza = new LinkedHashMap<String, Object>();
        traza.put("Type", error.getClassName());
        traza.put("Code", codigo);
        traza.put("Cause", causa == error ? null : causa.getClassName());
        traza.put("Frames", lineas(error, causa));
        return traza;
    }

    /** Primeras lineas de la causa y las lineas propias de este servicio. */
    private static List<String> lineas(IThrowableProxy error, IThrowableProxy causa) {
        var lineas = new ArrayList<String>();
        agregar(lineas, causa, 5);
        agregar(lineas, error, causa == error ? 0 : 3);
        return lineas;
    }

    private static void agregar(List<String> lineas, IThrowableProxy error, int primeras) {
        StackTraceElementProxy[] pila = error.getStackTraceElementProxyArray();
        if (pila == null) return;
        for (int i = 0; i < pila.length && lineas.size() < MAX_LINEAS; i++) {
            StackTraceElement e = pila[i].getStackTraceElement();
            if (i >= primeras && !e.getClassName().startsWith(PAQUETE)) continue;
            String linea = nombre(e) + ":" + e.getLineNumber();
            if (!lineas.contains(linea)) lineas.add(linea);
        }
    }
}
