package com.bga.facturacion_services.facturacion.infrastructure.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.encoder.LayoutWrappingEncoder;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.TimeBasedRollingPolicy;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Elige la salida segun facturacion.log.destino.
 * archivo: todo al archivo diario; en consola solo arranque y errores.
 * consola: todo a la salida estandar, para contenedores.
 */
public class SalidaLog extends AppenderBase<ILoggingEvent> {
    private static final Pattern FECHA = Pattern.compile("%d\\{([^,}]+)}");

    private String destino = "archivo";
    private String archivo;
    private String dias = "30";
    private String zonaHoraria = FormatoLogJson.ZONA_POR_DEFECTO;
    private String componente = "facturacion-services";

    private ConsoleAppender<ILoggingEvent> consola;
    private RollingFileAppender<ILoggingEvent> diario;
    private boolean soloConsola;

    public void setDestino(String destino) { this.destino = destino; }
    public void setArchivo(String archivo) { this.archivo = archivo; }
    public void setDias(String dias) { this.dias = dias; }
    public void setZonaHoraria(String zonaHoraria) { this.zonaHoraria = zonaHoraria; }
    public void setComponente(String componente) { this.componente = componente; }

    @Override
    public void start() {
        soloConsola = "consola".equalsIgnoreCase(destino == null ? "" : destino.trim());
        consola = new ConsoleAppender<>();
        consola.setContext(getContext());
        consola.setName("CONSOLA");
        consola.setEncoder(codificador());
        consola.start();
        if (!soloConsola) {
            diario = crearDiario();
            // Si no se puede escribir el archivo, los eventos no se pierden.
            if (!diario.isStarted()) {
                diario = null;
                soloConsola = true;
            }
        }
        super.start();
    }

    @Override
    protected void append(ILoggingEvent evento) {
        // FacturacionServicesApplication registra este mismo fallo como CRITICAL.
        if ("org.springframework.boot.SpringApplication".equals(evento.getLoggerName())
                && "Application run failed".equals(evento.getMessage())) return;
        if (soloConsola) {
            consola.doAppend(evento);
            return;
        }
        diario.doAppend(evento);
        if (evento.getLevel().isGreaterOrEqual(Level.ERROR)
                || FormatoLogJson.tieneMarca(evento, RegistroLog.ARRANQUE))
            consola.doAppend(evento);
    }

    @Override
    public void stop() {
        super.stop();
        if (diario != null) diario.stop();
        if (consola != null) consola.stop();
    }

    private RollingFileAppender<ILoggingEvent> crearDiario() {
        var salida = new RollingFileAppender<ILoggingEvent>();
        salida.setContext(getContext());
        salida.setName("ARCHIVO");
        // Sin setFile, el archivo del dia en curso tambien lleva la fecha en el nombre.
        var rotacion = new TimeBasedRollingPolicy<ILoggingEvent>();
        rotacion.setContext(getContext());
        rotacion.setParent(salida);
        rotacion.setFileNamePattern(conZona(archivo, zonaHoraria));
        rotacion.setMaxHistory(dias());
        rotacion.start();
        salida.setRollingPolicy(rotacion);
        salida.setEncoder(codificador());
        salida.start();
        return salida;
    }

    /** El corte del archivo usa la misma zona horaria que TimeStamp. */
    static String conZona(String patron, String zona) {
        if (patron == null) return null;
        String id = FormatoLogJson.zona(zona).getId();
        return FECHA.matcher(patron).replaceFirst(Matcher.quoteReplacement("%d{") + "$1," + Matcher.quoteReplacement(id) + "}");
    }

    private int dias() {
        try { return Math.max(0, Integer.parseInt(dias.trim())); }
        catch (RuntimeException ex) { return 30; }
    }

    private LayoutWrappingEncoder<ILoggingEvent> codificador() {
        var formato = new FormatoLogJson();
        formato.setContext(getContext());
        formato.setZonaHoraria(zonaHoraria);
        formato.setComponente(componente);
        formato.start();
        var codificador = new LayoutWrappingEncoder<ILoggingEvent>();
        codificador.setContext(getContext());
        codificador.setCharset(StandardCharsets.UTF_8);
        codificador.setLayout(formato);
        codificador.start();
        return codificador;
    }
}
