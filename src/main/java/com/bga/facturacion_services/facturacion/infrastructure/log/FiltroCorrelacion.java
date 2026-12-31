package com.bga.facturacion_services.facturacion.infrastructure.log;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

/** Asigna un identificador de correlacion a cada peticion y lo devuelve en la respuesta. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FiltroCorrelacion extends OncePerRequestFilter {
    public static final String ENCABEZADO = "X-Correlation-Id";
    private static final Logger log = LoggerFactory.getLogger(FiltroCorrelacion.class);

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        respuesta.setHeader(ENCABEZADO, RegistroLog.iniciarCorrelacion());
        try {
            cadena.doFilter(peticion, respuesta);
        } catch (ServletException | IOException | RuntimeException ex) {
            Throwable error = ex instanceof ServletException && ex.getCause() != null ? ex.getCause() : ex;
            log.error("Error no controlado en {}", ruta(peticion), error);
            throw ex;
        } finally {
            RegistroLog.cerrarCorrelacion();
        }
    }

    /** Plantilla de la ruta, sin parametros ni valores que puedan identificar a un cliente. */
    public static String ruta(HttpServletRequest peticion) {
        if (peticion == null) return "ruta desconocida";
        Object plantilla = peticion.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return peticion.getMethod() + " " + (plantilla == null ? "ruta desconocida" : plantilla);
    }
}
