package com.bga.facturacion_services.facturacion.infrastructure.correo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado;
import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado.Pendiente;
import com.bga.facturacion_services.facturacion.application.NotificacionCorreoFactura;
import com.bga.facturacion_services.facturacion.application.NotificacionCorreoFactura.Envio;
import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.HistorialFacturaOracle;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.HistorialFacturaOracle.Guardada;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CorreoPendienteJobTest {
    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-12-30T16:00:00-04:00");
    private static final Clock RELOJ = Clock.fixed(AHORA.toInstant(), ZoneOffset.ofHours(-4));

    private final MarcaCorreoEnviado marcas = mock(MarcaCorreoEnviado.class);
    private final HistorialFacturaOracle historial = mock(HistorialFacturaOracle.class);
    private final NotificacionCorreoFactura correo = mock(NotificacionCorreoFactura.class);
    private final RegistroFactura registro = registro("500", "CUF1", null);

    @BeforeEach
    void preparar() {
        when(correo.disponible()).thenReturn(true);
        when(marcas.reservar(anyLong(), anyString())).thenReturn(true);
        when(historial.obtenerGuardada(anyLong())).thenReturn(new Guardada(registro, "CI"));
    }

    @Test
    void reservaYPublicaElCorreo() {
        pendientes(new Pendiente(10, "CI", "500"));
        when(correo.facturaEmitida(registro)).thenReturn(Envio.PUBLICADO);

        job("2026-12-30", false, 50).publicar();

        verify(marcas).pendientes(LocalDateTime.parse("2026-12-30T00:00:00"), false, 50);
        verify(marcas).reservar(10, "CI");
        verify(correo).facturaEmitida(registro);
        verify(marcas, never()).liberar(anyLong(), anyString());
    }

    @Test
    void liberaLaReservaYEsperaAntesDeReintentarSiKafkaFalla() {
        pendientes(new Pendiente(10, "CI", "500"));
        when(correo.facturaEmitida(registro)).thenReturn(Envio.FALLIDO);
        var job = job("2026-12-30", false, 50);

        job.publicar();
        job.publicar();

        verify(marcas).liberar(10, "CI");
        verify(correo, times(1)).facturaEmitida(registro);
        verify(marcas).pendientes(any(), anyBoolean(), org.mockito.ArgumentMatchers.eq(51));
    }

    @Test
    void liberaLaReservaSiElEnvioLanzaUnError() {
        pendientes(new Pendiente(10, "CI", "500"));
        when(correo.facturaEmitida(registro)).thenThrow(new IllegalStateException("falla"));

        job("2026-12-30", false, 50).publicar();

        verify(marcas).liberar(10, "CI");
    }

    @Test
    void detieneElCicloTrasTresFallosSeguidos() {
        pendientes(LongStream.rangeClosed(1, 10).mapToObj(i -> new Pendiente(i, "CI", "500")).toArray(Pendiente[]::new));
        when(correo.facturaEmitida(registro)).thenReturn(Envio.FALLIDO);

        job("2026-12-30", false, 50).publicar();

        verify(correo, times(3)).facturaEmitida(registro);
    }

    @Test
    void respetaLaCantidadPorCiclo() {
        pendientes(LongStream.rangeClosed(1, 5).mapToObj(i -> new Pendiente(i, "CI", "500")).toArray(Pendiente[]::new));
        when(correo.facturaEmitida(registro)).thenReturn(Envio.PUBLICADO);

        job("2026-12-30", true, 2).publicar();

        verify(marcas).pendientes(LocalDateTime.parse("2026-12-30T00:00:00"), true, 2);
        verify(correo, times(2)).facturaEmitida(registro);
    }

    @Test
    void noEnviaSiOtraInstanciaReservo() {
        pendientes(new Pendiente(10, "CI", "500"));
        when(marcas.reservar(10, "CI")).thenReturn(false);

        job("2026-12-30", false, 50).publicar();

        verify(correo, never()).facturaEmitida(any());
        verify(marcas, never()).liberar(anyLong(), anyString());
    }

    @Test
    void noEnviaSiLaFacturaLeidaEsDeOtraTablaUOtroDocumento() {
        pendientes(new Pendiente(10, "DFT", "500"), new Pendiente(11, "CI", "999"));

        job("2026-12-30", false, 50).publicar();

        verify(marcas, never()).reservar(anyLong(), anyString());
        verify(correo, never()).facturaEmitida(any());
    }

    @Test
    void noConsultaNadaConElCorreoDesactivado() {
        when(correo.disponible()).thenReturn(false);

        job("2026-12-30", false, 50).publicar();

        verifyNoInteractions(marcas, historial);
    }

    @Test
    void limitaLaBusquedaALaVentanaDeDias() {
        assertThat(job("2026-12-01", false, 50).desde()).isEqualTo(LocalDateTime.parse("2026-12-29T00:00:00"));
        assertThat(job("2026-12-30T15:40:00", false, 50).desde()).isEqualTo(LocalDateTime.parse("2026-12-30T15:40:00"));
        assertThat(job("", false, 50).desde()).isNull();
        assertThatThrownBy(() -> job("30/12/2026", false, 50)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void soloIntentaPublicarConEstadoSin908() throws Exception {
        for (String codigo : List.of("901", "902", "904", "905", "907"))
            assertThat(kafka(codigo).facturaEmitida(registro)).as(codigo).isEqualTo(Envio.OMITIDO);
        assertThat(kafka(null).facturaEmitida(registro)).isEqualTo(Envio.FALLIDO);
        assertThat(kafka("908").facturaEmitida(registro("500", " ", null))).isEqualTo(Envio.OMITIDO);
        assertThat(kafka("908").facturaEmitida(registro("500", "CUF1", "ANULADA"))).isEqualTo(Envio.OMITIDO);
        // Con 908 llega a publicar. El broker invalido hace fallar la publicacion sin salir a la red.
        assertThat(kafka("908").facturaEmitida(registro)).isEqualTo(Envio.FALLIDO);
    }

    private CorreoPendienteJob job(String desde, boolean lote, int cantidad) {
        return new CorreoPendienteJob(marcas, historial, correo, RELOJ, desde, 2, lote, cantidad);
    }

    private void pendientes(Pendiente... filas) {
        when(marcas.pendientes(any(), anyBoolean(), anyInt())).thenReturn(List.of(filas));
    }

    private static CorreoFacturaKafka kafka(String estado) throws Exception {
        DataSource fuente = mock(DataSource.class);
        Connection con = mock(Connection.class);
        CallableStatement llamada = mock(CallableStatement.class);
        when(fuente.getConnection()).thenReturn(con);
        when(con.prepareCall(anyString())).thenReturn(llamada);
        when(llamada.getString(3)).thenReturn(estado);
        when(llamada.getString(4)).thenReturn("COD000");
        return new CorreoFacturaKafka(new ObjectMapper(), true, "broker-invalido", "topic", "a@b.c", "2",
                null, null, new EstadoSinFiscal(fuente));
    }

    private static RegistroFactura registro(String idFeel, String cuf, String marca) {
        var linea = new Factura.Linea(new Factura.Item("P1", "99100", "620000", "Servicio", 58,
                BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO), BigDecimal.TEN);
        var factura = new Factura(UUID.randomUUID(), 77, "COMPRA_VENTA", AHORA,
                new Factura.Emisor("123456012", "Emisor", "Santa Cruz", "Calle 1", 0, 0, "3333333"),
                new Factura.Cliente(5, "987654", null, "Cliente"), 1, "web", List.of(linea), BigDecimal.ZERO,
                BigDecimal.TEN, BigDecimal.TEN,
                new Factura.DatosVenta(1, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO, null, null, null, "c@d.e"));
        return new RegistroFactura(factura, new ResultadoEmision(ResultadoEmision.Estado.ACEPTADA, "feel", false,
                idFeel, marca, "application/pdf", null, cuf, null, null));
    }
}
