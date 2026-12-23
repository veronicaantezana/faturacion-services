package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import com.bga.facturacion_services.facturacion.application.MarcaCorreoEnviado;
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
public class CorreoContingenciaOracle implements MarcaCorreoEnviado {
    private static final int CURSOR = -10;
    private static final String MARCAR = "{ call GANADERO.SPR_MARCAR_CORREO_WEB(?,?,?,?) }";
    private static final String LISTAR = "{ call GANADERO.SPR_LISTAR_CORREOS_CONTINGENCIA(?,?,?) }";

    private final DataSource oracle;

    public CorreoContingenciaOracle(@Qualifier("oracleAltaDataSource") DataSource oracle) {
        this.oracle = oracle;
    }

    public void marcar(long identificador, String origen) {
        try (Connection con = oracle.getConnection()) {
            con.setAutoCommit(false);
            try (CallableStatement llamada = con.prepareCall(MARCAR)) {
                llamada.setLong(1, identificador);
                if (origen == null || origen.isBlank()) llamada.setNull(2, Types.VARCHAR);
                else llamada.setString(2, origen.trim());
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
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "No se pudo marcar el correo. Compile GANADERO.SPR_MARCAR_CORREO_WEB en la conexion GANADERO.", ex);
        }
    }

    public List<Pendiente> pendientesContingencia() {
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(LISTAR)) {
            llamada.registerOutParameter(1, CURSOR);
            llamada.registerOutParameter(2, Types.VARCHAR);
            llamada.registerOutParameter(3, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(2);
            if (!"COD000".equals(codigo)) {
                String detalle = llamada.getString(3);
                throw new IllegalStateException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
            }
            try (ResultSet rs = (ResultSet) llamada.getObject(1)) {
                var filas = new ArrayList<Pendiente>();
                while (rs.next()) filas.add(new Pendiente(rs.getLong("IDENTIFICADOR"), rs.getString("ORIGEN")));
                return filas;
            }
        } catch (RuntimeException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "No se pudo leer los correos de contingencia. Compile GANADERO.SPR_LISTAR_CORREOS_CONTINGENCIA.", ex);
        }
    }
}
