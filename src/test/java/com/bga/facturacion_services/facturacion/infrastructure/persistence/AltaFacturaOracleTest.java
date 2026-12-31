package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bga.facturacion_services.facturacion.domain.CompraVenta;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.domain.SolicitudFactura;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AltaFacturaOracleTest {
    @Test
    void enviaElDescuentoGlobalEnElUltimoParametro() throws Exception {
        DataSource fuente = mock(DataSource.class);
        Connection con = mock(Connection.class);
        CallableStatement llamada = mock(CallableStatement.class);
        when(fuente.getConnection()).thenReturn(con);
        when(con.prepareCall(anyString())).thenReturn(llamada);
        when(llamada.getString(40)).thenReturn("COD000");
        var factura = new CompraVenta().construir(UUID.randomUUID(), 101, OffsetDateTime.now(),
                new Factura.Emisor("123456012", "Emisor", "La Paz", "Calle 1", 0, 0, "0"),
                new SolicitudFactura("COMPRA_VENTA", new Factura.Cliente(5, "987654", null, "Cliente"),
                        1, "web", List.of(new Factura.Item("P1", "99100", "620000", "Servicio",
                        58, BigDecimal.ONE, new BigDecimal("100"), BigDecimal.ZERO)), BigDecimal.TEN));

        new AltaFacturaOracle(fuente, new ObjectMapper(), "SIST", 0, 1).registrar(factura);

        List<String> parametros = Pattern.compile("(?m)^\\s*(p(?:In|Out)\\w+)\\s+(?:IN|OUT)\\b")
                .matcher(Files.readString(Path.of("src/main/resources/db/oracle/ganadero/SPR_REGISTRAR_FACTURA_WEB.sql")))
                .results().map(m -> m.group(1)).toList();
        var sql = ArgumentCaptor.forClass(String.class);
        verify(con).prepareCall(sql.capture());
        assertThat(sql.getValue().chars().filter(c -> c == '?').count()).isEqualTo(parametros.size());
        assertThat(parametros.indexOf("pOutCodError") + 1).isEqualTo(40);
        assertThat(parametros.indexOf("pInMontoTotal") + 1).isEqualTo(18);
        assertThat(parametros.indexOf("pInMontoDescuento") + 1).isEqualTo(42);
        verify(llamada).setBigDecimal(18, new BigDecimal("90.00"));
        verify(llamada).setBigDecimal(42, new BigDecimal("10.00"));
    }
}
