package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import com.bga.facturacion_services.facturacion.infrastructure.rest.EventoFeelResponse;
import com.bga.facturacion_services.facturacion.infrastructure.rest.FacturaEventoFeelResponse;
import com.bga.facturacion_services.facturacion.infrastructure.rest.PaginaEventosFeel;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

@Repository
public class EventoFeelOracle {
    private static final int CURSOR = -10;
    private static final String LISTAR = "{ call GANADERO.SPR_LISTAR_EVENTOS_FEEL(?,?,?,?,?,?,?) }";
    private static final String FACTURAS = "{ call GANADERO.SPR_LISTAR_FACTURAS_EVENTO_FEEL(?,?,?,?) }";

    private final DataSource oracle;

    public EventoFeelOracle(@Qualifier("oracleAltaDataSource") DataSource oracle) {
        this.oracle = oracle;
    }

    public PaginaEventosFeel listar(String texto, int pagina, int tamano) {
        int paginaConsulta = pagina < 1 ? 1 : pagina;
        int tamanoConsulta = tamano < 1 || tamano > 50 ? 10 : tamano;
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(LISTAR)) {
            llamada.setString(1, textoBusqueda(texto));
            llamada.setInt(2, paginaConsulta);
            llamada.setInt(3, tamanoConsulta);
            llamada.registerOutParameter(4, CURSOR);
            llamada.registerOutParameter(5, Types.INTEGER);
            llamada.registerOutParameter(6, Types.VARCHAR);
            llamada.registerOutParameter(7, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(6);
            if (!"COD000".equals(codigo)) {
                String detalle = llamada.getString(7);
                throw new IllegalArgumentException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
            }
            try (ResultSet rs = (ResultSet) llamada.getObject(4)) {
                var filas = new ArrayList<EventoFeelResponse>();
                while (rs.next()) filas.add(mapear(rs));
                return new PaginaEventosFeel(filas, paginaConsulta, tamanoConsulta, llamada.getInt(5));
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalArgumentException(
                    "No se pudo leer los eventos. Compile GANADERO.SPR_LISTAR_EVENTOS_FEEL en la conexion GANADERO.");
        }
    }

    public List<FacturaEventoFeelResponse> facturas(long idEvento) {
        if (idEvento <= 0) throw new IllegalArgumentException("Falta el id del evento");
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(FACTURAS)) {
            llamada.setLong(1, idEvento);
            llamada.registerOutParameter(2, CURSOR);
            llamada.registerOutParameter(3, Types.VARCHAR);
            llamada.registerOutParameter(4, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(3);
            if (!"COD000".equals(codigo)) {
                String detalle = llamada.getString(4);
                throw new IllegalArgumentException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
            }
            try (ResultSet rs = (ResultSet) llamada.getObject(2)) {
                var filas = new ArrayList<FacturaEventoFeelResponse>();
                while (rs.next()) filas.add(mapearFactura(rs));
                return filas;
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalArgumentException(
                    "No se pudo leer las facturas del evento. Compile GANADERO.SPR_LISTAR_FACTURAS_EVENTO_FEEL en la conexion GANADERO.");
        }
    }

    private static String textoBusqueda(String texto) {
        if (texto == null || texto.isBlank()) return null;
        String limpio = texto.trim().replace("%", "").replace("_", "");
        if (limpio.isBlank()) return null;
        return limpio.length() > 80 ? limpio.substring(0, 80) : limpio;
    }

    private static EventoFeelResponse mapear(ResultSet rs) throws SQLException {
        return new EventoFeelResponse(
                rs.getLong("ID_EVENTO"),
                entero(rs, "TIPO"),
                texto(rs, "INIT_STAMP"),
                texto(rs, "END_STAMP"),
                texto(rs, "REFERENCIA"),
                texto(rs, "ESTADO"),
                texto(rs, "LAST_USER"),
                texto(rs, "LAST_STAMP"));
    }

    private static String texto(ResultSet rs, String columna) throws SQLException {
        String valor = rs.getString(columna);
        return valor == null ? "" : valor.trim();
    }

    private static FacturaEventoFeelResponse mapearFactura(ResultSet rs) throws SQLException {
        return new FacturaEventoFeelResponse(
                rs.getLong("IDENTIFICADOR"),
                largo(rs, "NRO_FACTURA_SIN"),
                enteroTexto(rs, "SUCURSAL_SIN"),
                texto(rs, "CLIENTE"),
                texto(rs, "MONTO_TOTAL"),
                texto(rs, "CUF"),
                texto(rs, "ESTADO_FEEL"),
                texto(rs, "ESTADO_SIN"),
                enteroTexto(rs, "CONTINGENCIA"),
                texto(rs, "ORIGEN"),
                texto(rs, "EMAIL"),
                enteroTexto(rs, "CANT_ENVIO_CORREO"));
    }

    private static Long largo(ResultSet rs, String columna) throws SQLException {
        String valor = rs.getString(columna);
        if (valor == null || valor.isBlank()) return null;
        try {
            return Long.valueOf(valor.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Integer enteroTexto(ResultSet rs, String columna) throws SQLException {
        String valor = rs.getString(columna);
        if (valor == null || valor.isBlank()) return null;
        try {
            return Integer.valueOf(valor.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Integer entero(ResultSet rs, String columna) throws SQLException {
        int valor = rs.getInt(columna);
        return rs.wasNull() ? null : valor;
    }
}
