package com.bga.facturacion_services.facturacion.infrastructure.paquete;

import com.bga.facturacion_services.facturacion.application.AltaFacturaTerceros;
import com.bga.facturacion_services.facturacion.application.AltaFacturaWeb;
import com.bga.facturacion_services.facturacion.application.ProveedorFacturacion;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.LoteMasivoOracle;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/** Toma las facturas web de lote masivo en M y las envia a FEEL. */
public class LoteMasivoJob {
    private static final Logger log = LoggerFactory.getLogger(LoteMasivoJob.class);
    private final LoteMasivoOracle lotes;
    private final ProveedorFacturacion proveedor;
    private final AltaFacturaWeb altaOracle;
    private final AltaFacturaTerceros altaTerceros;
    private final int cantidad;

    public LoteMasivoJob(LoteMasivoOracle lotes, ProveedorFacturacion proveedor,
                         AltaFacturaWeb altaOracle, AltaFacturaTerceros altaTerceros, int cantidad) {
        this.lotes = lotes;
        this.proveedor = proveedor;
        this.altaOracle = altaOracle;
        this.altaTerceros = altaTerceros;
        this.cantidad = cantidad;
    }

    @Scheduled(fixedDelayString = "${facturacion.lote.ms:15000}")
    public void enviar() {
        if (lotes == null || !"feel".equals(proveedor.codigo())) return;
        RegistroLog.ciclo(this::procesar);
    }

    private void procesar() {
        List<LoteMasivoOracle.Pendiente> pendientes;
        try {
            pendientes = lotes.tomar(cantidad);
        } catch (RuntimeException ex) {
            log.error("No se pudieron tomar las facturas de lote masivo", ex);
            return;
        }
        if (pendientes.isEmpty()) return;
        pendientes.sort(java.util.Comparator.comparingLong(LoteMasivoOracle.Pendiente::nroSolicitud));
        log.info("Lote masivo: se tomaron {} facturas", pendientes.size());
        for (int i = 0; i < pendientes.size(); i++) {
            LoteMasivoOracle.Pendiente pendiente = pendientes.get(i);
            boolean respondioFeel = false;
            try {
                ResultadoEmision resultado = proveedor.enviarJson(pendiente.jsonEnvio());
                if (resultado.estado() == ResultadoEmision.Estado.PENDIENTE_CONFIRMACION) {
                    devolverDesde(pendientes, i);
                    log.error("Factura {} {} solicitud {} sin respuesta de FEEL. Vuelve a M.",
                            pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud());
                    return;
                }
                respondioFeel = true;
                if ("DFT".equals(pendiente.origen())) {
                    altaTerceros.guardarRespuestaFeel(
                            new AltaFacturaTerceros.Resultado(pendiente.idFactura(), pendiente.nroSolicitud()), resultado);
                } else {
                    altaOracle.guardarRespuestaFeel(
                            new AltaFacturaWeb.Resultado(pendiente.idFactura(), pendiente.nroSolicitud()), resultado);
                }
                if (resultado.enviadaAFeel()) {
                    log.info("Factura {} {} solicitud {} de lote enviada a FEEL. Estado {}",
                            pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), resultado.estado());
                } else {
                    log.warn("Factura {} {} solicitud {} de lote rechazada por FEEL. Estado {} Codigo {}",
                            pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), resultado.estado(),
                            RegistroLog.codigoFeel(resultado.respuestaJson(), resultado.mensaje()));
                    devolverDesde(pendientes, i + 1);
                    return;
                }
            } catch (RuntimeException ex) {
                if (!respondioFeel) devolverDesde(pendientes, i);
                else devolverDesde(pendientes, i + 1);
                log.error("No se envio la factura {} {} solicitud {} del lote",
                        pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), ex);
                return;
            }
        }
    }

    private void devolverDesde(List<LoteMasivoOracle.Pendiente> pendientes, int desde) {
        for (int i = desde; i < pendientes.size(); i++) {
            LoteMasivoOracle.Pendiente pendiente = pendientes.get(i);
            try { lotes.devolver(pendiente.origen(), pendiente.nroSolicitud()); }
            catch (RuntimeException ex) {
                log.error("No se pudo devolver la factura {} {} solicitud {} a M.",
                        pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), ex);
            }
        }
    }
}
