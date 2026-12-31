package com.bga.facturacion_services.facturacion.infrastructure.correo;

import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Types;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** El estado del SIN lo devuelve GANADERO.SPR_OBTENER_ESTADO_SIN_WEB. */
public final class EstadoSinFiscal {
    private static final Logger log = LoggerFactory.getLogger(EstadoSinFiscal.class);
    private static final String LLAMADA = "{ call GANADERO.SPR_OBTENER_ESTADO_SIN_WEB(?,?,?,?,?) }";

    private final DataSource oracle;

    public EstadoSinFiscal(DataSource oracle) {
        this.oracle = oracle;
    }

    public String leer(String idDocFiscal, String idExterno) {
        Long id = id(idDocFiscal);
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(LLAMADA)) {
            if (id == null) llamada.setNull(1, Types.NUMERIC);
            else llamada.setLong(1, id);
            if (idExterno == null || idExterno.isBlank()) llamada.setNull(2, Types.VARCHAR);
            else llamada.setString(2, idExterno.trim());
            llamada.registerOutParameter(3, Types.VARCHAR);
            llamada.registerOutParameter(4, Types.VARCHAR);
            llamada.registerOutParameter(5, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(4);
            if (codigo != null && !"COD000".equals(codigo)) {
                log.warn("No se pudo leer el estado SIN. Codigo {}", RegistroLog.codigoSeguro(codigo));
                return null;
            }
            String estado = llamada.getString(3);
            return estado == null ? null : estado.trim();
        } catch (SQLException ex) {
            log.error("No se pudo leer el estado SIN. Revise GANADERO.SPR_OBTENER_ESTADO_SIN_WEB", ex);
            return null;
        }
    }

    private static Long id(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try {
            long valor = Long.parseLong(texto.trim());
            return valor > 0 ? valor : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
