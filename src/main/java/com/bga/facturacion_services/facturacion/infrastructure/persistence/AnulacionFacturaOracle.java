package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import com.bga.facturacion_services.facturacion.infrastructure.provider.AnulacionFeelDatos;
import com.bga.facturacion_services.facturacion.infrastructure.provider.FeelClienteHttp.FeelRechazoException;
import com.bga.facturacion_services.facturacion.infrastructure.rest.AnulacionWebResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Repository
public class AnulacionFacturaOracle {
    private static final int CURSOR = -10;
    private static final String LEER = "{ call GANADERO.SPR_OBTENER_DATOS_ANULACION_WEB(?,?,?,?) }";
    private static final String MARCAR = "{ call GANADERO.SPR_REGISTRAR_ANULACION_WEB(?,?,?,?) }";
    private static final String LEER_TERCEROS = "{ call GANADERO.SPR_OBTENER_DATOS_ANULACION_TERCEROS(?,?,?,?) }";
    private static final String MARCAR_TERCEROS = "{ call GANADERO.SPR_REGISTRAR_ANULACION_TERCEROS(?,?,?,?) }";

    private final DataSource oracle;
    private final ObjectMapper json;
    private final RestClient restClient;
    private final String baseUrl;

    public AnulacionFacturaOracle(@Qualifier("oracleAltaDataSource") DataSource oracle, ObjectMapper json,
                                  RestClient feelRestClient, @org.springframework.beans.factory.annotation.Value("${feel.base-url:}") String baseUrl) {
        this.oracle = oracle;
        this.json = json;
        this.restClient = feelRestClient;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
    }

    public AnulacionWebResponse anular(long identificador, int codigoMotivo, String origen) {
        boolean terceros = "DFT".equalsIgnoreCase(origen == null ? "" : origen.trim());
        Datos datos = leer(identificador, terceros);
        validar(datos);
        String idErp = AnulacionFeelDatos.idDocFiscalErp(datos.jsonEnvio, json);
        if (idErp.isBlank() && terceros)
            idErp = "T-" + identificador;
        String numero = AnulacionFeelDatos.numeroFactura(datos.numeroFacturaSin, datos.jsonEnvio, json);
        if (idErp.isBlank())
            throw new IllegalArgumentException("Esta factura no tiene guardado el identificador que se envio a FEEL");
        if (numero.isBlank())
            throw new IllegalArgumentException("Esta factura no tiene numero de FEEL para anular");
        String mensaje = enviar(datos.nit, datos.cuf, numero, idErp, codigoMotivo);
        marcar(identificador, codigoMotivo, terceros);
        return new AnulacionWebResponse(identificador, codigoMotivo, "ANULADA", mensaje);
    }

    private void validar(Datos datos) {
        if (!AnulacionFeelDatos.SECTORES.contains(datos.sector))
            throw new IllegalArgumentException("El sector " + datos.sector + " no esta habilitado para anular en este canal");
        if ("A".equals(datos.estadoFactura) || datos.motivoAnulacion > 0)
            throw new IllegalArgumentException("La factura ya esta anulada");
        if (!"E".equals(datos.estadoSolicitud) || datos.cuf.isBlank())
            throw new IllegalArgumentException("Solo se anula una factura que FEEL ya recibio y que tiene CUF");
    }

    /** Siempre anularSync. Una anulacion no se encola ni se manda como contingencia. */
    private String enviar(String nit, String cuf, String numero, String idErp, int codigoMotivo) {
        if (baseUrl.isEmpty())
            throw new IllegalArgumentException("Falta configurar feel.base-url con la URL de FEEL");
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("nitEmisor", Long.parseLong(nit));
        cuerpo.put("cuf", cuf);
        cuerpo.put("numeroFactura", numero);
        cuerpo.put("idDocFiscalERP", idErp);
        cuerpo.put("codigoMotivo", codigoMotivo);
        String respuesta;
        try {
            respuesta = restClient.post().uri(AnulacionFeelDatos.ruta(baseUrl))
                    .contentType(MediaType.APPLICATION_JSON).body(cuerpo)
                    .retrieve().body(String.class);
        } catch (RestClientResponseException ex) {
            throw new FeelRechazoException("FEEL respondio " + ex.getStatusCode().value() + " al anular");
        } catch (RestClientException ex) {
            throw new IllegalArgumentException("No se pudo anular en FEEL: " + ex.getMessage());
        }
        return interpretar(respuesta);
    }

    public static String interpretar(String cuerpo) {
        JsonNode raiz;
        try {
            raiz = new ObjectMapper().readTree(cuerpo == null ? "" : cuerpo);
        } catch (Exception ex) {
            throw new FeelRechazoException("FEEL devolvio una anulacion que no es JSON");
        }
        JsonNode respuesta = raiz.get("respuesta");
        String codigo = respuesta == null ? "" : respuesta.path("codRespuesta").asText("").trim();
        String texto = respuesta == null ? "" : respuesta.path("txtRespuesta").asText("").trim();
        if (!"0".equals(codigo))
            throw new FeelRechazoException(texto.isBlank() ? "FEEL rechazo la anulacion" : "FEEL: " + texto);
        return texto.isBlank() ? "Anulacion aceptada por FEEL" : texto;
    }

    private Datos leer(long identificador, boolean terceros) {
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(terceros ? LEER_TERCEROS : LEER)) {
            llamada.setLong(1, identificador);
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
                if (!rs.next())
                    throw new IllegalArgumentException("No esta la factura web para anular");
                int motivo = rs.getInt("COD_MOTIVO_ANULACION");
                if (rs.wasNull()) motivo = 0;
                long numero = rs.getLong("NRO_FACTURA_SIN");
                if (rs.wasNull()) numero = 0;
                int sector = rs.getInt("COD_DOCUMENTO_SECTOR");
                return new Datos(texto(rs, "NIT_EMISOR"), texto(rs, "CUF"), numero, sector,
                        texto(rs, "COD_ESTADO_SOLICITUD"), texto(rs, "COD_ESTADO_FACTURA"), motivo,
                        rs.getString("JSON_DATO_ENVIO"));
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalArgumentException(
                    terceros
                            ? "No se pudo leer la factura para anular. Compile GANADERO.SPR_OBTENER_DATOS_ANULACION_TERCEROS en la conexion GANADERO."
                            : "No se pudo leer la factura para anular. Compile GANADERO.SPR_OBTENER_DATOS_ANULACION_WEB en la conexion GANADERO.");
        }
    }

    private void marcar(long identificador, int codigoMotivo, boolean terceros) {
        try (Connection con = oracle.getConnection()) {
            con.setAutoCommit(false);
            try (CallableStatement llamada = con.prepareCall(terceros ? MARCAR_TERCEROS : MARCAR)) {
                llamada.setLong(1, identificador);
                llamada.setInt(2, codigoMotivo);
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
            }
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    terceros
                            ? "FEEL anulo la factura, pero no se pudo marcar en Oracle. Compile GANADERO.SPR_REGISTRAR_ANULACION_TERCEROS."
                            : "FEEL anulo la factura, pero no se pudo marcar en Oracle. Compile GANADERO.SPR_REGISTRAR_ANULACION_WEB.");
        }
    }

    private static String texto(ResultSet rs, String columna) throws SQLException {
        String valor = rs.getString(columna);
        return valor == null ? "" : valor.trim();
    }

    private record Datos(String nit, String cuf, long numeroFacturaSin, int sector, String estadoSolicitud,
                         String estadoFactura, int motivoAnulacion, String jsonEnvio) {}
}
