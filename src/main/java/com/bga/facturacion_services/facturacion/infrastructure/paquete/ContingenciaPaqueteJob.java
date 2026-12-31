package com.bga.facturacion_services.facturacion.infrastructure.paquete;

import com.bga.facturacion_services.facturacion.application.AltaFacturaTerceros;
import com.bga.facturacion_services.facturacion.application.AltaFacturaWeb;
import com.bga.facturacion_services.facturacion.application.ProveedorFacturacion;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.ContingenciaPaqueteOracle;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/** Toma las facturas web de contingencia en C y las envia a FEEL. */
public class ContingenciaPaqueteJob {
    private static final Logger log = LoggerFactory.getLogger(ContingenciaPaqueteJob.class);
    private final ContingenciaPaqueteOracle paquetes;
    private final ProveedorFacturacion proveedor;
    private final AltaFacturaWeb altaOracle;
    private final AltaFacturaTerceros altaTerceros;
    private final int cantidad;

    public ContingenciaPaqueteJob(ContingenciaPaqueteOracle paquetes, ProveedorFacturacion proveedor,
                                  AltaFacturaWeb altaOracle, AltaFacturaTerceros altaTerceros, int cantidad) {
        this.paquetes = paquetes;
        this.proveedor = proveedor;
        this.altaOracle = altaOracle;
        this.altaTerceros = altaTerceros;
        this.cantidad = cantidad;
    }

    @Scheduled(fixedDelayString = "${facturacion.paquete.contingencia-ms:15000}")
    public void enviar() {
        if (paquetes == null || !"feel".equals(proveedor.codigo())) return;
        RegistroLog.ciclo(this::procesar);
    }

    private void procesar() {
        List<ContingenciaPaqueteOracle.Pendiente> pendientes;
        try {
            pendientes = paquetes.tomar(cantidad);
        } catch (RuntimeException ex) {
            log.error("No se pudieron tomar las facturas de contingencia por paquete", ex);
            return;
        }
        if (pendientes.isEmpty()) return;
        log.info("Paquete de contingencia: se tomaron {} facturas", pendientes.size());
        for (ContingenciaPaqueteOracle.Pendiente pendiente : pendientes) {
            boolean respondioFeel = false;
            try {
                ResultadoEmision resultado = proveedor.enviarJson(pendiente.jsonEnvio());
                if (resultado.estado() == ResultadoEmision.Estado.PENDIENTE_CONFIRMACION) {
                    paquetes.devolver(pendiente.origen(), pendiente.nroSolicitud());
                    log.error("Factura {} {} solicitud {} sin respuesta de FEEL. Vuelve a C.",
                            pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud());
                    continue;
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
                    log.info("Factura {} {} solicitud {} enviada a FEEL. Estado {}",
                            pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), resultado.estado());
                } else {
                    log.warn("Factura {} {} solicitud {} rechazada por FEEL. Estado {} Codigo {}",
                            pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), resultado.estado(),
                            RegistroLog.codigoFeel(resultado.respuestaJson(), resultado.mensaje()));
                }
            } catch (RuntimeException ex) {
                if (!respondioFeel) {
                    try { paquetes.devolver(pendiente.origen(), pendiente.nroSolicitud()); }
                    catch (RuntimeException fallo) {
                        log.error("No se pudo devolver la factura {} {} solicitud {} a C.",
                                pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), fallo);
                    }
                }
                log.error("No se envio la factura {} {} solicitud {} del paquete",
                        pendiente.origen(), pendiente.idFactura(), pendiente.nroSolicitud(), ex);
            }
        }
    }
}
