package com.bga.facturacion_services.facturacion.infrastructure.log;

import java.util.List;
import java.util.regex.Pattern;

/** Respaldo que oculta datos internos o personales antes de escribir un mensaje en el log. */
public final class EnmascaradorLog {
    private static final int LARGO_MAXIMO = 2000;

    private record Regla(Pattern patron, String reemplazo) {
        Regla(String patron, String reemplazo) { this(Pattern.compile(patron), reemplazo); }
    }

    private static final List<Regla> REGLAS = List.of(
            new Regla("(?i)\\(?\\s*DESCRIPTION\\s*=\\s*\\(.*", "[CONEXION]"),
            new Regla("(?i)jdbc:[^\\s'\",\\])]+", "[CONEXION]"),
            new Regla("(?i)\\b(?:https?|ftp|tcp|ssl|ldap|file)://[^\\s'\"<>]+", "[URL]"),
            new Regla("(?i)\\b(?:bearer|basic)\\s+[A-Za-z0-9._~+/=-]{8,}", "[TOKEN]"),
            new Regla("\\beyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]*", "[TOKEN]"),
            new Regla("(?i)\\b(password|passwd|pwd|clave|contrase(?:n|ñ)a|secret|secreto|token|api[_-]?key|authorization)"
                    + "(\"?\\s*[=:]\\s*\"?)[^\\s,;&\"'}]+", "$1$2[SECRETO]"),
            new Regla("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "[CORREO]"),
            new Regla("(?i)\\b[a-z]:[\\\\/][^\\s'\"<>|]*", "[RUTA]"),
            new Regla("\\\\\\\\[^\\s'\"]+", "[RUTA]"),
            new Regla("(?<![\\w.])/(?:home|Users|opt|var|etc|tmp|usr|app|apps|srv|mnt|data|root|logs?)(?:/[^\\s'\"<>]*)?", "[RUTA]"),
            new Regla("(?<![\\w.])(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d{1,5})?(?![\\w.]*\\d)", "[IP]"),
            new Regla("(?i)\\b(?:[a-z0-9-]+\\.)+(?:bo|local|lan|corp|internal|intra|svc|cluster)(?::\\d{1,5})?\\b", "[HOST]"),
            new Regla("(?i)\\b(?:localhost|[a-z][a-z0-9-]*(?:\\.[a-z0-9-]+)+):\\d{2,5}\\b", "[HOST]"),
            // "CI 123" es el origen de la factura en los workers; solo se oculta si viene como ci= o ci:.
            new Regla("(?i)\\b(nit|nitEmisor|numeroDocumento|cufd?|tarjeta|numeroTarjeta|cuenta|telefono|celular)"
                    + "(\"?\\s*[=:]?\\s*\"?)[0-9A-F]*\\d[0-9A-F-]{4,}", "$1$2[OCULTO]"),
            new Regla("(?i)\\b(ci|documento)(\"?\\s*[=:]\\s*\"?)\\d[0-9A-Z-]{3,}", "$1$2[OCULTO]"),
            new Regla("\\b(?=[0-9A-Fa-f]*[A-Fa-f])(?=[0-9A-Fa-f]*\\d)[0-9A-Fa-f]{32,}\\b", "[OCULTO]"),
            new Regla("(?<![\\w-])\\d{13,19}(?![\\w-])", "[OCULTO]"));

    private EnmascaradorLog() {}

    public static String limpiar(String texto) {
        if (texto == null || texto.isEmpty()) return "";
        String limpio = texto.length() > LARGO_MAXIMO ? texto.substring(0, LARGO_MAXIMO) + "..." : texto;
        for (Regla regla : REGLAS) limpio = regla.patron().matcher(limpio).replaceAll(regla.reemplazo());
        return limpio;
    }
}
