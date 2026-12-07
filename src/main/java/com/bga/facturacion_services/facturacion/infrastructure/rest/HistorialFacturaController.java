package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.infrastructure.pdf.FacturaPdf;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.AnulacionFacturaOracle;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.HistorialFacturaOracle;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/facturacion/facturas/web")
public class HistorialFacturaController {
    private final HistorialFacturaOracle historial;
    private final AnulacionFacturaOracle anulacion;

    public HistorialFacturaController(HistorialFacturaOracle historial, AnulacionFacturaOracle anulacion) {
        this.historial = historial;
        this.anulacion = anulacion;
    }

    @PostMapping("/{identificador}/anular")
    public AnulacionWebResponse anular(@PathVariable long identificador, @Valid @RequestBody AnularFacturaWebRequest solicitud) {
        return anulacion.anular(identificador, solicitud.codigoMotivo(), solicitud.origen());
    }

    @GetMapping("/{identificador}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable long identificador) {
        var registro = historial.obtenerParaPdf(identificador);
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
            @RequestParam(value = "antesDeTerceros", required = false) Long antesDeTerceros) {
        return historial.listar("web", nit, antesDe, antesDeTerceros);
    }
}
