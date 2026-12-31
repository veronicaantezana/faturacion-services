package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.application.AltaFacturaWeb;
import com.bga.facturacion_services.facturacion.application.RegistrarEmpresa;
import com.bga.facturacion_services.facturacion.application.puntoventa.RegistrarPuntoVenta;
import com.bga.facturacion_services.facturacion.application.sucursal.RegistrarSucursal;
import com.bga.facturacion_services.facturacion.application.EmitirFactura.FacturaNoEncontrada;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.JpaFacturaStore.Conflicto;
import com.bga.facturacion_services.facturacion.infrastructure.provider.CatalogoProductosFeel.CatalogoNoDisponible;
import com.bga.facturacion_services.facturacion.infrastructure.provider.CufdFeel.CufdNoDisponible;
import com.bga.facturacion_services.facturacion.infrastructure.provider.FeelClienteHttp.FeelRechazoException;
import com.bga.facturacion_services.facturacion.infrastructure.rest.EmisionCompraVentaController.EmisionNoConfirmada;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import com.bga.facturacion_services.facturacion.infrastructure.log.FiltroCorrelacion;
import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.request.WebRequest;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalida(IllegalArgumentException ex) { return problema(400, ex, ex.getMessage()); }
    @ExceptionHandler(AltaFacturaWeb.Rechazo.class)
    ProblemDetail altaRechazada(AltaFacturaWeb.Rechazo ex) { return problema(400, ex, ex.getMessage()); }
    @ExceptionHandler(FacturaNoEncontrada.class)
    ProblemDetail inexistente(FacturaNoEncontrada ex) { return problema(404, ex, ex.getMessage()); }
    @ExceptionHandler(Conflicto.class)
    ProblemDetail conflicto(Conflicto ex) { return problema(409, ex, ex.getMessage()); }
    @ExceptionHandler(RegistrarEmpresa.NitRegistrado.class)
    ProblemDetail nitRegistrado(RegistrarEmpresa.NitRegistrado ex) { return problema(409, ex, ex.getMessage()); }
    @ExceptionHandler(RegistrarSucursal.PuntoRegistrado.class)
    ProblemDetail puntoRegistrado(RegistrarSucursal.PuntoRegistrado ex) { return problema(409, ex, ex.getMessage()); }
    @ExceptionHandler(RegistrarPuntoVenta.PuntoExistente.class)
    ProblemDetail puntoExistente(RegistrarPuntoVenta.PuntoExistente ex) { return problema(409, ex, ex.getMessage()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail duplicada(DataIntegrityViolationException ex) {
        return problema(409, ex, "Solicitud concurrente; reintente con la misma Idempotency-Key");
    }
    @ExceptionHandler(EmisionNoConfirmada.class)
    ProblemDetail noConfirmada(EmisionNoConfirmada ex) { return problema(503, ex, ex.getMessage()); }
    @ExceptionHandler(CatalogoNoDisponible.class)
    ProblemDetail catalogo(CatalogoNoDisponible ex) { return problema(502, ex, ex.getMessage()); }
    @ExceptionHandler(CufdNoDisponible.class)
    ProblemDetail cufd(CufdNoDisponible ex) { return problema(502, ex, ex.getMessage()); }
    @ExceptionHandler(FeelRechazoException.class)
    ProblemDetail feel(FeelRechazoException ex) { return problema(502, ex, ex.getMessage()); }
    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail estado(IllegalStateException ex) { return problema(500, ex, ex.getMessage()); }
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var detalle = problema(400, ex, "Datos de factura invalidos");
        detalle.setProperty("errores", ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage()).toList());
        return ResponseEntity.badRequest().body(detalle);
    }
    private ProblemDetail problema(int status, Exception ex, String detalle) {
        registrar(status, ex);
        var problema = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detalle);
        problema.setProperty("mensaje", detalle);
        return problema;
    }

    /** Solo tipo, codigo y ruta. El texto de la excepcion puede traer datos del cliente. */
    private static void registrar(int status, Exception ex) {
        var atributos = RequestContextHolder.getRequestAttributes();
        String ruta = FiltroCorrelacion.ruta(atributos instanceof ServletRequestAttributes s ? s.getRequest() : null);
        String codigo = RegistroLog.codigo(ex);
        if (status >= 500 || codigo.startsWith("ORA-") || codigo.startsWith("PLS-"))
            log.error("Respuesta {} en {}", status, ruta, ex);
        else
            log.warn("Respuesta {} en {}. Tipo {} Codigo {}", status, ruta, ex.getClass().getSimpleName(), codigo);
    }
}
