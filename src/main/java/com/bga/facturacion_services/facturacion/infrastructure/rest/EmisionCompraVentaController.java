package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.application.EmitirFactura;
import com.bga.facturacion_services.facturacion.application.EmitirFactura.FacturaNoEncontrada;
import com.bga.facturacion_services.facturacion.application.FacturaStore;
import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import com.bga.facturacion_services.facturacion.infrastructure.pdf.FacturaPdf;
import com.bga.facturacion_services.facturacion.infrastructure.provider.AnulacionFeelDatos;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/facturacion/facturas")
public class EmisionCompraVentaController {
    private static final Logger log = LoggerFactory.getLogger(EmisionCompraVentaController.class);
    private final EmitirFactura facturas;
    private final FacturaStore store;

    public EmisionCompraVentaController(EmitirFactura facturas, FacturaStore store) {
        this.facturas = facturas;
        this.store = store;
    }

    @GetMapping("/{numero}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable long numero) {
        var registro = store.buscarPorNumero(numero).orElseThrow(() -> new FacturaNoEncontrada(numero));
        if (!"908".equals(FacturaEmitidaResponse.codigoRecepcion(registro.emision().respuestaJson())))
            throw new IllegalArgumentException("No se puede descargar el PDF: el SIN todavía no respondió 908.");
        long visible = AnulacionFeelDatos.numeroOficial(registro.emision().respuestaJson(), numero);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"factura-" + visible + ".pdf\"")
                .body(FacturaPdf.generar(registro));
    }

    @PostMapping("/emitir")
    public ResponseEntity<FacturaEmitidaResponse> emitir(@Valid @RequestBody EmitirCompraVentaRequest solicitud) {
        String clave = "fe" + UUID.randomUUID().toString().replace("-", "");
        int sector = solicitud.codigoDocumentoSector() == null ? 1 : solicitud.codigoDocumentoSector();
        var registro = RegistroLog.operacion(log, "emision sector " + sector,
                () -> facturas.emitir(clave, solicitud.toDomain()), EmisionCompraVentaController::describir);
        return ResponseEntity.created(URI.create("/api/v1/facturacion/facturas/" + registro.factura().numero()))
                .body(FacturaEmitidaResponse.desde(registro));
    }

    private static RegistroLog.Resultado describir(RegistroFactura registro) {
        var emision = registro.emision();
        var detalle = new StringBuilder();
        if (registro.alta() != null) {
            detalle.append("Factura CI ").append(registro.alta().idComplemento())
                    .append(" solicitud ").append(registro.alta().nroSolicitud());
        } else {
            String externo = registro.factura().feel() == null ? null : registro.factura().feel().idDocFiscalErp();
            if (externo != null && externo.matches("T-\\d{1,18}")) detalle.append("Factura DFT ").append(externo.substring(2));
            else detalle.append("Factura ").append(registro.factura().numero());
        }
        detalle.append(" Estado ").append(emision.estado());
        boolean correcto = emision.enviadaAFeel() || emision.encoladaPaquete();
        String codigo = RegistroLog.codigoFeel(emision.respuestaJson(), emision.mensaje());
        if (!correcto || !"sin codigo".equals(codigo)) detalle.append(" Codigo ").append(codigo);
        return new RegistroLog.Resultado(correcto, detalle.toString());
    }

    public static final class EmisionNoConfirmada extends RuntimeException {
        public EmisionNoConfirmada(String mensaje) { super(mensaje); }
    }
}
