package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado;
import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.application.NotificacionCorreoFactura;
import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import com.bga.facturacion_services.facturacion.infrastructure.pdf.FacturaPdf;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.AnulacionFacturaOracle;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.HistorialFacturaOracle;
import com.bga.facturacion_services.facturacion.infrastructure.provider.FeelVerificarDocumento;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/facturacion/facturas/web")
public class HistorialFacturaController {
    private static final Logger log = LoggerFactory.getLogger(HistorialFacturaController.class);
    private final HistorialFacturaOracle historial;
    private final AnulacionFacturaOracle anulacion;
    private final NotificacionCorreoFactura correo;
    private final FeelVerificarDocumento verificarDocumento;
    private final MarcaCorreoEnviado marcaCorreo;

    public HistorialFacturaController(HistorialFacturaOracle historial, AnulacionFacturaOracle anulacion,
                                      NotificacionCorreoFactura correo, FeelVerificarDocumento verificarDocumento,
                                      MarcaCorreoEnviado marcaCorreo) {
        this.historial = historial;
        this.anulacion = anulacion;
        this.correo = correo;
        this.verificarDocumento = verificarDocumento;
        this.marcaCorreo = marcaCorreo;
    }

    @PostMapping("/{identificador}/anular")
    public AnulacionWebResponse anular(@PathVariable long identificador, @Valid @RequestBody AnularFacturaWebRequest solicitud) {
        return RegistroLog.operacion(log, "anulacion factura " + origen(solicitud.origen()) + identificador
                + " motivo " + solicitud.codigoMotivo(), () -> {
            AnulacionWebResponse respuesta = anulacion.anular(identificador, solicitud.codigoMotivo(), solicitud.origen());
            try {
                if (correo.facturaAnulada(historial.obtenerParaPdf(identificador)))
                    marcaCorreo.marcar(identificador, solicitud.origen());
            } catch (RuntimeException ex) {
                log.warn("La factura {} quedo anulada, pero no se publico el correo", identificador, ex);
            }
            return respuesta;
        }, r -> new RegistroLog.Resultado(true, "Estado " + RegistroLog.codigoSeguro(r.estado())));
    }

    @PostMapping("/{identificador}/revertir-anulacion")
    public AnulacionWebResponse revertir(@PathVariable long identificador,
                                         @RequestBody(required = false) RevertirAnulacionWebRequest solicitud) {
        String origen = solicitud == null ? "CI" : solicitud.origen();
        return RegistroLog.operacion(log, "reversion factura " + origen(origen) + identificador, () -> {
            AnulacionWebResponse respuesta = anulacion.revertir(identificador, origen);
            try {
                if (correo.facturaRevertida(historial.obtenerParaPdf(identificador)))
                    marcaCorreo.marcar(identificador, origen);
            } catch (RuntimeException ex) {
                log.warn("La factura {} quedo revertida, pero no se publico el correo", identificador, ex);
            }
            return respuesta;
        }, r -> new RegistroLog.Resultado(true, "Estado " + RegistroLog.codigoSeguro(r.estado())));
    }

    @PostMapping("/{identificador}/verificar-estado")
    public EstadoDocumentoFeelResponse verificarEstado(@PathVariable long identificador) {
        var registro = historial.obtenerParaPdf(identificador);
        var factura = registro.factura();
        var resultado = verificarDocumento.verificar(
                Long.parseLong(factura.emisor().nit()),
                factura.emisor().sucursal(),
                factura.emisor().puntoVenta(),
                registro.emision().cuf());
        return new EstadoDocumentoFeelResponse(
                resultado.codRespuesta(), resultado.txtRespuesta(), resultado.codEstado(),
                resultado.codigoRecepcion(), resultado.fueraLinea(), resultado.aviso());
    }

    @PostMapping("/{identificador}/correo")
    public CorreoWebResponse enviarCorreo(@PathVariable long identificador) {
        return RegistroLog.operacion(log, "reenvio de correo factura " + identificador, () -> {
            var guardada = historial.obtenerGuardada(identificador);
            // Reservar antes evita que el worker publique el mismo correo al mismo tiempo.
            boolean reservado = reservar(identificador, guardada.origen());
            try {
                correo.reenviar(guardada.registro());
            } catch (RuntimeException ex) {
                if (reservado) {
                    try { marcaCorreo.liberar(identificador, guardada.origen()); }
                    catch (RuntimeException fallo) {
                        log.warn("No se pudo liberar la reserva del correo de la factura {}", identificador, fallo);
                    }
                }
                throw ex;
            }
            if (!reservado) {
                try {
                    marcaCorreo.marcar(identificador, guardada.origen());
                } catch (RuntimeException ex) {
                    log.warn("El correo de la factura {} se publico, pero no se marco en el libro", identificador, ex);
                }
            }
            return new CorreoWebResponse("Correo publicado para el cliente.");
        }, r -> new RegistroLog.Resultado(true, "Estado PUBLICADO"));
    }

    private boolean reservar(long identificador, String origen) {
        try {
            return marcaCorreo.reservar(identificador, origen);
        } catch (RuntimeException ex) {
            log.warn("No se pudo reservar el correo de la factura {}", identificador, ex);
            return false;
        }
    }

    /** El origen llega del cliente; solo se registran los valores conocidos. */
    private static String origen(String valor) {
        String limpio = valor == null ? "" : valor.trim().toUpperCase();
        return "CI".equals(limpio) || "DFT".equals(limpio) ? limpio + " " : "";
    }

    @GetMapping("/original")
    public FacturaOriginalResponse original(@RequestParam("numero") long numero, @RequestParam("cuf") String cuf) {
        RegistroFactura registro = historial.buscarOriginal(numero, cuf);
        if (registro.factura().codigoDocumentoSector() == 24)
            throw new IllegalArgumentException("Esa factura ya es una nota. Elige la factura que se va a ajustar.");
        return FacturaOriginalResponse.desde(registro);
    }

    @GetMapping("/{identificador}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable long identificador) {
        var registro = historial.obtenerParaPdf(identificador);
        String codigo = historial.estadoSin(registro.emision().referencia());
        if (!"908".equals(codigo) && !"905".equals(codigo) && !"907".equals(codigo))
            throw new IllegalArgumentException(
                    "No se puede descargar el PDF hasta que el SIN responda 908, 905 si está anulada o 907 si se revirtió la anulación.");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"factura-" + identificador + ".pdf\"")
                .body(FacturaPdf.generar(registro));
    }

    @GetMapping("/{identificador}/envio")
    public EnvioFeelResponse envio(@PathVariable long identificador) {
        return historial.obtenerEnvio(identificador);
    }

    @GetMapping
    public List<FacturaWebResponse> listar(
            @RequestParam(value = "nit", required = false) String nit,
            @RequestParam(value = "antesDe", required = false) Long antesDe,
            @RequestParam(value = "antesDeTerceros", required = false) Long antesDeTerceros,
            @RequestParam(value = "fechaDesde", required = false) String fechaDesde,
            @RequestParam(value = "fechaHasta", required = false) String fechaHasta) {
        return historial.listar("web", nit, antesDe, antesDeTerceros, fecha(fechaDesde), fecha(fechaHasta)).stream()
                .map(this::alinearReversion)
                .toList();
    }

    private FacturaWebResponse alinearReversion(FacturaWebResponse fila) {
        String sin = fila.estadoObservacionSin() == null ? "" : fila.estadoObservacionSin().trim();
        String estado = fila.estadoFactura() == null ? "" : fila.estadoFactura().trim();
        if (!"907".equals(sin) || !"A".equalsIgnoreCase(estado)) return fila;
        try {
            anulacion.alinearReversionConfirmada(fila.identificador(), fila.origen());
        } catch (RuntimeException ex) {
            log.warn("La factura {} quedo en 907 y sigue en A", fila.identificador(), ex);
            return fila;
        }
        return fila.conEstadoFactura("P");
    }

    private static String fecha(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String texto = valor.trim();
        if (!texto.matches("\\d{4}-\\d{2}-\\d{2}"))
            throw new IllegalArgumentException("La fecha del historial debe tener el formato AAAA-MM-DD");
        return texto;
    }
}
