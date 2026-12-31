package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

@Repository
public class CorreoPendienteOracle implements MarcaCorreoEnviado {
    private static final int CURSOR = -10;
    private static final String MARCAR = "{ call GANADERO.SPR_MARCAR_CORREO_WEB(?,?,?,?) }";
    private static final String LISTAR = "{ call GANADERO.SPR_LISTAR_CORREOS_WEB(?,?,?,?,?,?) }";
    private static final String RESERVAR = "{ call GANADERO.SPR_RESERVAR_CORREO_WEB(?,?,?,?,?) }";
    private static final String LIBERAR = "{ call GANADERO.SPR_LIBERAR_CORREO_WEB(?,?,?,?) }";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DataSource oracle;

    public CorreoPendienteOracle(@Qualifier("oracleAltaDataSource") DataSource oracle) {
        this.oracle = oracle;
    }

    public void marcar(long identificador, String origen) {
        actualizar(MARCAR, "SPR_MARCAR_CORREO_WEB", identificador, origen, false);
    }

    public boolean reservar(long identificador, String origen) {
        return actualizar(RESERVAR, "SPR_RESERVAR_CORREO_WEB", identificador, origen, true);
    }

    public void liberar(long identificador, String origen) {
        actualizar(LIBERAR, "SPR_LIBERAR_CORREO_WEB", identificador, origen, false);
    }

    private boolean actualizar(String sql, String procedimiento, long identificador, String origen,
                               boolean devuelveReserva) {
        int codigoSalida = devuelveReserva ? 4 : 3;
        try (Connection con = oracle.getConnection()) {
            con.setAutoCommit(false);
            try (CallableStatement llamada = con.prepareCall(sql)) {
                llamada.setLong(1, identificador);
                if (origen == null || origen.isBlank()) llamada.setNull(2, Types.VARCHAR);
                else llamada.setString(2, origen.trim());
                if (devuelveReserva) llamada.registerOutParameter(3, Types.NUMERIC);
                llamada.registerOutParameter(codigoSalida, Types.VARCHAR);
                llamada.registerOutParameter(codigoSalida + 1, Types.VARCHAR);
                llamada.execute();
                revisar(llamada.getString(codigoSalida), llamada.getString(codigoSalida + 1));
                boolean hecho = !devuelveReserva || llamada.getInt(3) == 1;
                con.commit();
                return hecho;
            } catch (SQLException | RuntimeException ex) {
                con.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "No se pudo actualizar el correo. Revise GANADERO." + procedimiento + " en la conexion GANADERO.", ex);
        }
    }

    public List<Pendiente> pendientes(LocalDateTime desde, boolean incluirLote, int cantidad) {
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(LISTAR)) {
            if (desde == null) llamada.setNull(1, Types.VARCHAR);
            else llamada.setString(1, FECHA.format(desde));
            llamada.setInt(2, incluirLote ? 1 : 0);
            llamada.setInt(3, cantidad);
            llamada.registerOutParameter(4, CURSOR);
            llamada.registerOutParameter(5, Types.VARCHAR);
            llamada.registerOutParameter(6, Types.VARCHAR);
            llamada.execute();
            revisar(llamada.getString(5), llamada.getString(6));
            try (ResultSet rs = (ResultSet) llamada.getObject(4)) {
                var filas = new ArrayList<Pendiente>();
                while (rs.next()) filas.add(new Pendiente(rs.getLong("IDENTIFICADOR"), rs.getString("ORIGEN"),
                        rs.getString("ID_DOC_FISCAL_FEEL")));
                return filas;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "No se pudo leer los correos pendientes. Compile GANADERO.SPR_LISTAR_CORREOS_WEB.", ex);
        }
    }

    private static void revisar(String codigo, String detalle) {
        if (!"COD000".equals(codigo))
            throw new IllegalStateException(detalle == null || detalle.isBlank() ? String.valueOf(codigo) : codigo + " " + detalle);
    }
}
