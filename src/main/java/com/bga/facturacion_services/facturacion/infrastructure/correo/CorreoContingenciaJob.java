package com.bga.facturacion_services.facturacion.infrastructure.correo;

import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado;
import com.bga.facturacion_services.facturacion.application.NotificacionCorreoFactura;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.HistorialFacturaOracle;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/** Publica el correo de las facturas en contingencia cuando el SIN ya dejo 908. */
public class CorreoContingenciaJob {
    private static final Logger log = LoggerFactory.getLogger(CorreoContingenciaJob.class);
    private final MarcaCorreoEnviado marcas;
    private final HistorialFacturaOracle historial;
    private final NotificacionCorreoFactura correo;

    public CorreoContingenciaJob(MarcaCorreoEnviado marcas, HistorialFacturaOracle historial,
                                 NotificacionCorreoFactura correo) {
        this.marcas = marcas;
        this.historial = historial;
        this.correo = correo;
    }

    @Scheduled(fixedDelayString = "${facturacion.correo.contingencia-ms:180000}")
    public void publicar() {
        Set<String> vistas = new HashSet<>();
        int enviados = 0;
        while (enviados < 500) {
            List<MarcaCorreoEnviado.Pendiente> pagina;
            try {
                pagina = marcas.pendientesContingencia();
            } catch (RuntimeException ex) {
                log.warn("No se pudo leer la lista de correos de contingencia: {}", ex.getMessage());
                return;
            }
            if (pagina.isEmpty()) return;
            boolean avanzo = false;
            for (MarcaCorreoEnviado.Pendiente pendiente : pagina) {
                if (enviados >= 500) return;
                String clave = pendiente.origen() + ":" + pendiente.identificador();
                if (!vistas.add(clave)) continue;
                try {
                    if (correo.reenviar(historial.obtenerParaPdf(pendiente.identificador()))) {
                        marcas.marcar(pendiente.identificador(), pendiente.origen());
                        enviados++;
                        avanzo = true;
                    }
                } catch (RuntimeException ex) {
                    log.warn("No se publico el correo de la factura {} {}: {}",
                            pendiente.origen(), pendiente.identificador(), ex.getMessage());
                }
            }
            if (!avanzo) return;
        }
    }
}
