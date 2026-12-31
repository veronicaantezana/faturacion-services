package com.bga.facturacion_services.facturacion.infrastructure.persistence;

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
public class ContingenciaPaqueteOracle {
    private static final int CURSOR = -10;
    private static final String TOMAR = "{ call GANADERO.SPR_TOMAR_CONTINGENCIA_PAQUETE_WEB(?,?,?,?) }";
    private static final String DEVOLVER = "{ call GANADERO.SPR_DEVOLVER_CONTINGENCIA_PAQUETE_WEB(?,?,?,?) }";

    private final DataSource oracle;

    public ContingenciaPaqueteOracle(@Qualifier("oracleAltaDataSource") DataSource oracle) {
        this.oracle = oracle;
    }

    public List<Pendiente> tomar(int cantidad) {
        try (Connection con = oracle.getConnection()) {
            con.setAutoCommit(false);
            try (CallableStatement llamada = con.prepareCall(TOMAR)) {
                llamada.setInt(1, cantidad);
                llamada.registerOutParameter(2, CURSOR);
                llamada.registerOutParameter(3, Types.VARCHAR);
                llamada.registerOutParameter(4, Types.VARCHAR);
                llamada.execute();
                String codigo = llamada.getString(3);
                if (!"COD000".equals(codigo)) {
                    con.rollback();
                    String detalle = llamada.getString(4);
                    throw new IllegalStateException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
                }
                var filas = new ArrayList<Pendiente>();
                try (ResultSet rs = (ResultSet) llamada.getObject(2)) {
                    while (rs.next()) {
                        filas.add(new Pendiente(rs.getString("ORIGEN"), rs.getLong("ID_FACTURA"),
                                rs.getLong("NRO_SOLICITUD"), rs.getString("JSON_ENVIO")));
                    }
                }
                con.commit();
                return filas;
            } catch (RuntimeException ex) {
                con.rollback();
                throw ex;
            }
        } catch (RuntimeException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "No se pudieron tomar las facturas de contingencia por paquete. Compile GANADERO.SPR_TOMAR_CONTINGENCIA_PAQUETE_WEB.",
                    ex);
        }
    }

    public void devolver(String origen, long nroSolicitud) {
        try (Connection con = oracle.getConnection()) {
            con.setAutoCommit(false);
            try (CallableStatement llamada = con.prepareCall(DEVOLVER)) {
                llamada.setString(1, origen);
                llamada.setLong(2, nroSolicitud);
                llamada.registerOutParameter(3, Types.VARCHAR);
                llamada.registerOutParameter(4, Types.VARCHAR);
                llamada.execute();
                String codigo = llamada.getString(3);
                if (!"COD000".equals(codigo)) {
                    con.rollback();
                    String detalle = llamada.getString(4);
                    throw new IllegalStateException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
                }
                con.commit();
            } catch (RuntimeException ex) {
                con.rollback();
                throw ex;
            }
        } catch (RuntimeException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "No se pudo devolver la solicitud de contingencia por paquete. Compile GANADERO.SPR_DEVOLVER_CONTINGENCIA_PAQUETE_WEB.",
                    ex);
        }
    }

    public record Pendiente(String origen, long idFactura, long nroSolicitud, String jsonEnvio) {}
}
