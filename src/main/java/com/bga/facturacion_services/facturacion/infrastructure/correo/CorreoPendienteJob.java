package com.bga.facturacion_services.facturacion.infrastructure.correo;

import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado;
import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado.Pendiente;
import com.bga.facturacion_services.facturacion.application.NotificacionCorreoFactura;
import com.bga.facturacion_services.facturacion.application.NotificacionCorreoFactura.Envio;
import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.HistorialFacturaOracle;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/** Publica en segundo plano el correo de las facturas del canal web que el SIN valido con 908. */
public class CorreoPendienteJob {
    private static final Logger log = LoggerFactory.getLogger(CorreoPendienteJob.class);
    private static final int FALLOS_SEGUIDOS = 3;
    private static final int MAXIMO_EN_ESPERA = 500;
    private static final Duration ESPERA_REINTENTO = Duration.ofMinutes(5);
    private static final Duration ESPERA_AVISO = Duration.ofMinutes(3);

    private final MarcaCorreoEnviado marcas;
    private final HistorialFacturaOracle historial;
    private final NotificacionCorreoFactura correo;
    private final Clock reloj;
    private final LocalDateTime inicio;
    private final int dias;
    private final boolean incluirLote;
    private final int cantidad;
    private final Map<String, Instant> enEspera = new HashMap<>();
    private Instant proximoAviso = Instant.MIN;

    public CorreoPendienteJob(MarcaCorreoEnviado marcas, HistorialFacturaOracle historial,
                              NotificacionCorreoFactura correo, Clock reloj, String desde, int dias,
                              boolean incluirLote, int cantidad) {
        if (dias < 1) throw new IllegalArgumentException("facturacion.correo.worker.dias debe ser 1 o mas");
        if (cantidad < 1 || cantidad > 500)
            throw new IllegalArgumentException("facturacion.correo.worker.cantidad debe estar entre 1 y 500");
        this.marcas = marcas;
        this.historial = historial;
        this.correo = correo;
        this.reloj = reloj;
        this.inicio = fecha(desde);
        this.dias = dias;
        this.incluirLote = incluirLote;
        this.cantidad = cantidad;
    }

    @Scheduled(fixedDelayString = "${facturacion.correo.worker.ms:15000}")
    public void publicar() {
        if (!correo.disponible()) return;
        RegistroLog.ciclo(this::procesar);
    }

    /** La fecha mas reciente entre el inicio configurado y la ventana de dias. */
    LocalDateTime desde() {
        if (inicio == null) return null;
        LocalDateTime ventana = LocalDate.now(reloj).minusDays(dias - 1L).atStartOfDay();
        return ventana.isAfter(inicio) ? ventana : inicio;
    }

    private void procesar() {
        Instant ahora = reloj.instant();
        enEspera.values().removeIf(hasta -> !hasta.isAfter(ahora));
        List<Pendiente> pendientes;
        try {
            pendientes = marcas.pendientes(desde(), incluirLote, cantidad + enEspera.size());
        } catch (RuntimeException ex) {
            if (!ahora.isBefore(proximoAviso)) {
                log.error("No se pudo leer la lista de correos pendientes. Revise GANADERO.SPR_LISTAR_CORREOS_WEB", ex);
                proximoAviso = ahora.plus(ESPERA_AVISO);
            }
            return;
        }
        proximoAviso = Instant.MIN;
        int atendidos = 0;
        int enviados = 0;
        int fallosSeguidos = 0;
        for (Pendiente pendiente : pendientes) {
            if (atendidos >= cantidad || fallosSeguidos >= FALLOS_SEGUIDOS) break;
            String clave = pendiente.origen() + ":" + pendiente.identificador();
            if (enEspera.containsKey(clave)) continue;
            atendidos++;
            Envio envio;
            try {
                envio = atender(pendiente);
            } catch (RuntimeException ex) {
                log.error("No se pudo procesar el correo de la factura {} {}",
                        pendiente.origen(), pendiente.identificador(), ex);
                return;
            }
            if (envio == null) continue;
            if (envio == Envio.PUBLICADO) {
                enviados++;
                fallosSeguidos = 0;
                continue;
            }
            if (envio == Envio.FALLIDO) fallosSeguidos++;
            if (enEspera.size() < MAXIMO_EN_ESPERA) enEspera.put(clave, reloj.instant().plus(ESPERA_REINTENTO));
        }
        if (enviados > 0) log.info("Correos publicados en este ciclo: {}", enviados);
        if (fallosSeguidos >= FALLOS_SEGUIDOS)
            log.warn("Ciclo de correos detenido tras {} fallos seguidos", fallosSeguidos);
    }

    /** Devuelve null cuando otra instancia ya tomo la factura. */
    private Envio atender(Pendiente pendiente) {
        RegistroFactura registro;
        try {
            var guardada = historial.obtenerGuardada(pendiente.identificador());
            registro = guardada.registro();
            String referencia = registro.emision().referencia();
            if (!pendiente.origen().equals(guardada.origen()) || referencia == null
                    || !referencia.equals(pendiente.idDocFiscalFeel())) {
                log.warn("Correo omitido: la factura {} {} no coincide con el documento leido",
                        pendiente.origen(), pendiente.identificador());
                return Envio.OMITIDO;
            }
        } catch (IllegalArgumentException ex) {
            log.warn("No se pudo leer la factura {} {} para el correo. Codigo {}",
                    pendiente.origen(), pendiente.identificador(), RegistroLog.codigo(ex));
            return Envio.FALLIDO;
        }
        if (!marcas.reservar(pendiente.identificador(), pendiente.origen())) return null;
        Envio envio;
        try {
            envio = correo.facturaEmitida(registro);
        } catch (RuntimeException ex) {
            log.error("No se publico el correo de la factura {} {}",
                    pendiente.origen(), pendiente.identificador(), ex);
            envio = Envio.FALLIDO;
        }
        if (envio != Envio.PUBLICADO) marcas.liberar(pendiente.identificador(), pendiente.origen());
        return envio;
    }

    private static LocalDateTime fecha(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String texto = valor.trim().replace(' ', 'T');
        try {
            return texto.length() == 10 ? LocalDate.parse(texto).atStartOfDay() : LocalDateTime.parse(texto);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(
                    "facturacion.correo.worker.desde debe tener el formato AAAA-MM-DD o AAAA-MM-DDTHH:MM:SS");
        }
    }
}
