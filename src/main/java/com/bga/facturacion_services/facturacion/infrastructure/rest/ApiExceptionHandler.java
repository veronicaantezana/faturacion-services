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
import org.springframework.web.context.request.WebRequest;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalida(IllegalArgumentException ex) { return problema(400, ex.getMessage()); }
    @ExceptionHandler(AltaFacturaWeb.Rechazo.class)
    ProblemDetail altaRechazada(AltaFacturaWeb.Rechazo ex) { return problema(400, ex.getMessage()); }
    @ExceptionHandler(FacturaNoEncontrada.class)
    ProblemDetail inexistente(FacturaNoEncontrada ex) { return problema(404, ex.getMessage()); }
    @ExceptionHandler(Conflicto.class)
    ProblemDetail conflicto(Conflicto ex) { return problema(409, ex.getMessage()); }
    @ExceptionHandler(RegistrarEmpresa.NitRegistrado.class)
    ProblemDetail nitRegistrado(RegistrarEmpresa.NitRegistrado ex) { return problema(409, ex.getMessage()); }
    @ExceptionHandler(RegistrarSucursal.PuntoRegistrado.class)
    ProblemDetail puntoRegistrado(RegistrarSucursal.PuntoRegistrado ex) { return problema(409, ex.getMessage()); }
    @ExceptionHandler(RegistrarPuntoVenta.PuntoExistente.class)
    ProblemDetail puntoExistente(RegistrarPuntoVenta.PuntoExistente ex) { return problema(409, ex.getMessage()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail duplicada(DataIntegrityViolationException ex) {
        return problema(409, "Solicitud concurrente; reintente con la misma Idempotency-Key");
    }
    @ExceptionHandler(EmisionNoConfirmada.class)
    ProblemDetail noConfirmada(EmisionNoConfirmada ex) { return problema(503, ex.getMessage()); }
    @ExceptionHandler(CatalogoNoDisponible.class)
    ProblemDetail catalogo(CatalogoNoDisponible ex) { return problema(502, ex.getMessage()); }
    @ExceptionHandler(CufdNoDisponible.class)
    ProblemDetail cufd(CufdNoDisponible ex) { return problema(502, ex.getMessage()); }
    @ExceptionHandler(FeelRechazoException.class)
    ProblemDetail feel(FeelRechazoException ex) { return problema(502, ex.getMessage()); }
    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail estado(IllegalStateException ex) { return problema(500, ex.getMessage()); }
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var detalle = problema(400, "Datos de factura invalidos");
        detalle.setProperty("errores", ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage()).toList());
        return ResponseEntity.badRequest().body(detalle);
    }
    private ProblemDetail problema(int status, String detalle) {
        var problema = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detalle);
        problema.setProperty("mensaje", detalle);
        return problema;
    }
}
