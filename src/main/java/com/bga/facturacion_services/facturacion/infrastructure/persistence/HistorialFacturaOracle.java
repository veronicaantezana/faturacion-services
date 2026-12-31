package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.domain.FeelMetadata;
import com.bga.facturacion_services.facturacion.infrastructure.rest.EnvioFeelResponse;
import com.bga.facturacion_services.facturacion.infrastructure.rest.FacturaWebResponse;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

@Repository
public class HistorialFacturaOracle {
    private static final int CURSOR = -10;
    private static final String LISTAR = "{ call GANADERO.SPR_LISTAR_FACTURAS_WEB(?,?,?,?,?,?,?,?,?) }";
    private static final String OBTENER = "{ call GANADERO.SPR_OBTENER_ENVIO_WEB(?,?,?,?,?) }";
    private static final String FACTURA = "{ call GANADERO.SPR_OBTENER_FACTURA_WEB(?,?,?,?,?) }";
    private static final String BUSCAR_ORIGINAL = "{ call GANADERO.SPR_BUSCAR_FACTURA_ORIGINAL_WEB(?,?,?,?,?) }";

    private final DataSource oracle;

    public HistorialFacturaOracle(@Qualifier("oracleAltaDataSource") DataSource oracle) {
        this.oracle = oracle;
    }

    public List<FacturaWebResponse> listar(String usuario, String nitEmisor, Long antesDe, Long antesDeTerceros,
                                          String fechaDesde, String fechaHasta) {
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(LISTAR)) {
            llamada.setString(1, usuario);
            if (nitEmisor == null || nitEmisor.isBlank()) llamada.setNull(2, Types.VARCHAR);
            else llamada.setString(2, nitEmisor.trim());
            if (antesDe == null) llamada.setNull(3, Types.NUMERIC);
            else llamada.setLong(3, antesDe);
            if (antesDeTerceros == null) llamada.setNull(4, Types.NUMERIC);
            else llamada.setLong(4, antesDeTerceros);
            if (fechaDesde == null || fechaDesde.isBlank()) llamada.setNull(5, Types.VARCHAR);
            else llamada.setString(5, fechaDesde.trim());
            if (fechaHasta == null || fechaHasta.isBlank()) llamada.setNull(6, Types.VARCHAR);
            else llamada.setString(6, fechaHasta.trim());
            llamada.registerOutParameter(7, CURSOR);
            llamada.registerOutParameter(8, Types.VARCHAR);
            llamada.registerOutParameter(9, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(8);
            if (!"COD000".equals(codigo)) {
                String detalle = llamada.getString(9);
                throw new IllegalArgumentException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
            }
            try (ResultSet rs = (ResultSet) llamada.getObject(7)) {
                var filas = new ArrayList<FacturaWebResponse>();
                while (rs.next()) filas.add(mapear(rs));
                return filas;
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalArgumentException(
                    "No se pudo leer el historial web. Compile GANADERO.SPR_LISTAR_FACTURAS_WEB en la conexion GANADERO.");
        }
    }

    public RegistroFactura buscarOriginal(long numero, String cuf) {
        if (numero <= 0 || cuf == null || cuf.isBlank())
            throw new IllegalArgumentException("Falta el numero o el CUF de la factura original");
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(BUSCAR_ORIGINAL)) {
            llamada.setLong(1, numero);
            llamada.setString(2, cuf.trim());
            llamada.registerOutParameter(3, Types.NUMERIC);
            llamada.registerOutParameter(4, Types.VARCHAR);
            llamada.registerOutParameter(5, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(4);
            if (!"COD000".equals(codigo)) {
                String detalle = llamada.getString(5);
                throw new IllegalArgumentException(detalle == null || detalle.isBlank() ? codigo : detalle);
            }
            long identificador = llamada.getLong(3);
            if (llamada.wasNull() || identificador <= 0)
                throw new IllegalArgumentException("No hay una factura de este canal con ese numero y ese CUF");
            return leer(identificador, false).registro();
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalArgumentException(
                    "No se pudo buscar la factura original. Compile GANADERO.SPR_BUSCAR_FACTURA_ORIGINAL_WEB en la conexion GANADERO.");
        }
    }

    public EnvioFeelResponse obtenerEnvio(long identificador) {
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(OBTENER)) {
            llamada.setLong(1, identificador);
            llamada.registerOutParameter(2, Types.CLOB);
            llamada.registerOutParameter(3, Types.CLOB);
            llamada.registerOutParameter(4, Types.VARCHAR);
            llamada.registerOutParameter(5, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(4);
            if (!"COD000".equals(codigo)) {
                String detalle = llamada.getString(5);
                throw new IllegalArgumentException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
            }
            return new EnvioFeelResponse(identificador, llamada.getString(2), llamada.getString(3));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalArgumentException(
                    "No se pudo leer el envio. Compile GANADERO.SPR_OBTENER_ENVIO_WEB en la conexion GANADERO.");
        }
    }

    public String estadoSin(String idDocFiscalFeel) {
        return new com.bga.facturacion_services.facturacion.infrastructure.correo.EstadoSinFiscal(oracle)
                .leer(idDocFiscalFeel, null);
    }

    /** Factura leida del libro y la tabla de la que salio: CI o DFT. */
    public record Guardada(RegistroFactura registro, String origen) {}

    public RegistroFactura obtenerParaPdf(long identificador) {
        return obtenerGuardada(identificador).registro();
    }

    public Guardada obtenerGuardada(long identificador) {
        return leer(identificador, true);
    }

    private Guardada leer(long identificador, boolean completar) {
        try (Connection con = oracle.getConnection();
             CallableStatement llamada = con.prepareCall(FACTURA)) {
            llamada.setLong(1, identificador);
            llamada.registerOutParameter(2, CURSOR);
            llamada.registerOutParameter(3, CURSOR);
            llamada.registerOutParameter(4, Types.VARCHAR);
            llamada.registerOutParameter(5, Types.VARCHAR);
            llamada.execute();
            String codigo = llamada.getString(4);
            if (!"COD000".equals(codigo)) {
                String detalle = llamada.getString(5);
                throw new IllegalArgumentException(detalle == null || detalle.isBlank() ? codigo : codigo + " " + detalle);
            }
            RegistroFactura armado;
            String origen;
            try (ResultSet cabecera = (ResultSet) llamada.getObject(2);
                 ResultSet detalle = (ResultSet) llamada.getObject(3)) {
                if (!cabecera.next())
                    throw new IllegalArgumentException("No esta la factura web para el PDF");
                var lineas = new ArrayList<Factura.Linea>();
                while (detalle.next()) lineas.add(linea(detalle));
                boolean ampliado = tieneColumna(cabecera, "JSON_RESPUESTA");
                origen = ampliado ? texto(cabecera, "ORIGEN")
                        : cabecera.getInt("COD_DOCUMENTO_SECTOR") == 11 ? "DFT" : "CI";
                armado = registro(cabecera, lineas, completar, ampliado);
            }
            if ("ANULADA".equals(armado.emision().mensaje())
                    && "907".equals(estadoSin(con, armado.emision().referencia()))
                    && quitarAnulacion(con, identificador, "DFT".equals(origen))) {
                ResultadoEmision emision = armado.emision();
                armado = new RegistroFactura(armado.factura(), new ResultadoEmision(
                        emision.estado(), emision.proveedor(), emision.simulado(), emision.referencia(), null,
                        emision.formato(), emision.solicitud(), emision.cuf(), emision.cufd(), emision.respuestaJson()));
            }
            return new Guardada(armado, origen);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalArgumentException(
                    "No se pudo armar el PDF. Compile GANADERO.SPR_OBTENER_FACTURA_WEB en la conexion GANADERO.");
        }
    }

    /** Permite seguir leyendo mientras no se compile la version ampliada del procedimiento. */
    private static boolean tieneColumna(ResultSet rs, String columna) throws SQLException {
        var meta = rs.getMetaData();
        for (int i = 1; i <= meta.getColumnCount(); i++)
            if (columna.equalsIgnoreCase(meta.getColumnLabel(i))) return true;
        return false;
    }

    static RegistroFactura registro(ResultSet rs, List<Factura.Linea> lineas, boolean completar, boolean ampliado)
            throws SQLException {
        long identificador = rs.getLong("IDENTIFICADOR");
        long numeroSin = rs.getLong("NRO_FACTURA_SIN");
        long numero = rs.wasNull() || numeroSin == 0 ? identificador : numeroSin;
        BigDecimal total = rs.getBigDecimal("MONTO_TOTAL");
        if (total == null) total = BigDecimal.ZERO;
        BigDecimal sujeto = rs.getBigDecimal("MONTO_TOTAL_SUJETO_IVA");
        if (sujeto == null) sujeto = total;
        BigDecimal cambio = rs.getBigDecimal("TIPO_CAMBIO");
        if (cambio == null) cambio = BigDecimal.ONE;
        BigDecimal montoMoneda = rs.getBigDecimal("MONTO_TOTAL_MONEDA");
        if (montoMoneda == null) montoMoneda = total;
        int moneda = rs.getInt("COD_MONEDA_SIN");
        if (rs.wasNull() || moneda == 0) moneda = 1;
        int pago = rs.getInt("COD_METODO_PAGO");
        if (rs.wasNull()) pago = 0;
        int tipoDocumento = rs.getInt("COD_TIPO_DOCUMENTO_IDENTIDAD");
        if (rs.wasNull() || tipoDocumento == 0) tipoDocumento = 1;
        int sector = rs.getInt("COD_DOCUMENTO_SECTOR");
        if (rs.wasNull() || sector == 0) sector = 1;
        BigDecimal oficial = rs.getBigDecimal("TIPO_CAMBIO_OFICIAL");
        BigDecimal ingreso = rs.getBigDecimal("INGRESO_DIFERENCIA_CAMBIO");
        FeelMetadata feel = switch (sector) {
            case 9 -> FeelMetadata.notaMonedaExtranjera(null, false, null, ingreso, 2, oficial, null);
            case 11 -> FeelMetadata.sectorEducativo(vacio(texto(rs, "NOMBRE_DEUDOR")), vacio(texto(rs, "PERIODO_FACTURADO")));
            default -> FeelMetadata.compraVenta();
        };
        int sucursal = rs.getInt("SUCURSAL_SIN");
        int punto = rs.getInt("COD_PUNTO_VENTA");
        String cuf = rs.getString("CUF");
        String leyenda = texto(rs, "LEYENDA");
        String jsonEnvio = texto(rs, "JSON_ENVIO");
        String direccion = texto(rs, "DIRECCION_SUCURSAL_SIN");
        String telefono = texto(rs, "CELULAR");
        OffsetDateTime fecha = momento(rs.getDate("FECHA_CREACION"), rs.getString("HORA_CREACION"));
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal gift = BigDecimal.ZERO;
        if (completar) {
            var guardados = new DatosGuardadosFeel(jsonEnvio, ampliado ? texto(rs, "JSON_RESPUESTA") : null);
            BigDecimal columna = ampliado ? rs.getBigDecimal("MONTO_DESCUENTO") : null;
            // Las facturas anteriores a que el alta guardara el descuento tienen 0 en la columna.
            descuento = columna != null && columna.signum() > 0
                    ? columna : guardados.monto("descuentoAdicional", columna);
            gift = guardados.monto("montoGiftCard", BigDecimal.ZERO);
            fecha = guardados.fechaEmision(fecha);
            if (telefono.isBlank()) telefono = guardados.dato("telefono");
            // La columna admite 200 caracteres; el JSON conserva la direccion completa.
            String completa = guardados.oficial("direccion");
            if (direccion.isBlank() || (completa.length() > direccion.length() && completa.startsWith(direccion)))
                direccion = completa;
            if (leyenda.isBlank()) leyenda = guardados.leyenda();
            if (numeroSin == 0) numero = guardados.numeroOficial(sector, numero);
        }
        String jsonLeyenda = leyenda.isBlank()
                ? null
                : new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("leyenda", leyenda).toString();
        String idFeel = texto(rs, "ID_DOC_FISCAL_FEEL");
        String marca = "A".equals(texto(rs, "COD_ESTADO_FACTURA")) ? "ANULADA" : null;
        var factura = new Factura(
                UUID.randomUUID(), numero, "COMPRA_VENTA", fecha,
                new Factura.Emisor(texto(rs, "NIT_EMISOR"), texto(rs, "RAZON_SOCIAL_EMISOR"), texto(rs, "MUNICIPIO_SIN"),
                        direccion, sucursal, punto, telefono),
                new Factura.Cliente(tipoDocumento, texto(rs, "NUMERO_DOCUMENTO"), rs.getString("COMPLEMENTO"),
                        texto(rs, "RAZON_SOCIAL_CLIENTE")),
                pago, texto(rs, "USUARIO"), lineas, descuento, total, sujeto,
                new Factura.DatosVenta(moneda, cambio, montoMoneda, gift, null, null, null, rs.getString("EMAIL")),
                sector, feel);
        var emision = new ResultadoEmision(ResultadoEmision.Estado.ACEPTADA, "feel", false,
                idFeel.isBlank() ? null : idFeel, marca,
                "application/pdf", jsonEnvio.isBlank() ? null : jsonEnvio, cuf, null, jsonLeyenda);
        return new RegistroFactura(factura, emision);
    }

    private static Factura.Linea linea(ResultSet rs) throws SQLException {
        String codigo = texto(rs, "COD_PRODUCTO_BG");
        if (codigo.isBlank()) codigo = texto(rs, "COD_PRODUCTO_SIN");
        int unidad = rs.getInt("COD_UNIDAD_MEDIDA");
        if (rs.wasNull()) unidad = 1;
        BigDecimal cantidad = rs.getBigDecimal("CANTIDAD");
        BigDecimal precio = rs.getBigDecimal("PRECIO_UNITARIO");
        BigDecimal descuento = rs.getBigDecimal("MONTO_DETALLE_DESCUENTO");
        BigDecimal subtotal = rs.getBigDecimal("MONTO_FACTURABLE");
        var item = new Factura.Item(codigo, texto(rs, "COD_PRODUCTO_SIN"), texto(rs, "COD_ACT_ECONOMICA"),
                texto(rs, "DESCRIPCION"), unidad,
                cantidad == null ? BigDecimal.ONE : cantidad,
                precio == null ? BigDecimal.ZERO : precio,
                descuento == null ? BigDecimal.ZERO : descuento);
        return new Factura.Linea(item, subtotal == null ? BigDecimal.ZERO : subtotal);
    }

    private static OffsetDateTime momento(Date dia, String hora) {
        var fecha = dia == null ? java.time.LocalDate.now() : dia.toLocalDate();
        LocalTime reloj;
        try {
            reloj = hora == null || hora.isBlank() ? LocalTime.MIDNIGHT : LocalTime.parse(hora.trim());
        } catch (RuntimeException ex) {
            reloj = LocalTime.MIDNIGHT;
        }
        return OffsetDateTime.of(fecha, reloj, ZoneOffset.ofHours(-4));
    }

    private static boolean quitarAnulacion(Connection con, long identificador, boolean terceros) {
        String llamadaSql = terceros
                ? "{ call GANADERO.SPR_REGISTRAR_REVERSION_TERCEROS(?,?,?) }"
                : "{ call GANADERO.SPR_REGISTRAR_REVERSION_WEB(?,?,?) }";
        try {
            boolean auto = con.getAutoCommit();
            con.setAutoCommit(false);
            try (CallableStatement llamada = con.prepareCall(llamadaSql)) {
                llamada.setLong(1, identificador);
                llamada.registerOutParameter(2, Types.VARCHAR);
                llamada.registerOutParameter(3, Types.VARCHAR);
                llamada.execute();
                if (!"COD000".equals(llamada.getString(2))) {
                    con.rollback();
                    return false;
                }
                con.commit();
                return true;
            } finally {
                con.setAutoCommit(auto);
            }
        } catch (SQLException ex) {
            return false;
        }
    }

    private static String estadoSin(Connection con, String idDocFiscal) {
        if (idDocFiscal == null || idDocFiscal.isBlank()) return null;
        long id;
        try {
            id = Long.parseLong(idDocFiscal.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
        if (id <= 0) return null;
        try (CallableStatement llamada = con.prepareCall("{ call GANADERO.SPR_OBTENER_ESTADO_SIN_WEB(?,?,?,?,?) }")) {
            llamada.setLong(1, id);
            llamada.setNull(2, Types.VARCHAR);
            llamada.registerOutParameter(3, Types.VARCHAR);
            llamada.registerOutParameter(4, Types.VARCHAR);
            llamada.registerOutParameter(5, Types.VARCHAR);
            llamada.execute();
            if (!"COD000".equals(llamada.getString(4))) return null;
            String estado = llamada.getString(3);
            return estado == null ? null : estado.trim();
        } catch (SQLException ex) {
            return null;
        }
    }

    private static String vacio(String valor) {
        return valor == null || valor.isBlank() ? null : valor;
    }

    private static String texto(ResultSet rs, String columna) throws SQLException {
        String valor = rs.getString(columna);
        return valor == null ? "" : valor.trim();
    }

    private static FacturaWebResponse mapear(ResultSet rs) throws SQLException {
        long numeroSin = rs.getLong("NRO_FACTURA_SIN");
        boolean sinNumero = rs.wasNull() || numeroSin == 0;
        return new FacturaWebResponse(
                rs.getLong("IDENTIFICADOR"),
                sinNumero ? null : numeroSin,
                fecha(rs.getDate("FECHA_CREACION"), rs.getString("HORA_CREACION")),
                rs.getString("NIT_EMISOR"),
                rs.getString("RAZON_SOCIAL_EMISOR"),
                rs.getString("RAZON_SOCIAL_CLIENTE"),
                rs.getString("NUMERO_DOCUMENTO"),
                rs.getString("COMPLEMENTO"),
                rs.getInt("COD_DOCUMENTO_SECTOR"),
                rs.getBigDecimal("MONTO_TOTAL") == null ? BigDecimal.ZERO : rs.getBigDecimal("MONTO_TOTAL"),
                rs.getString("CUF"),
                rs.getString("COD_ESTADO_SOLICITUD"),
                entero(rs, "SUCURSAL_SIN"),
                entero(rs, "COD_PUNTO_VENTA"),
                entero(rs, "COD_METODO_PAGO"),
                entero(rs, "COD_TIPO_DOCUMENTO_IDENTIDAD"),
                rs.getString("EMAIL"),
                rs.getString("ORIGEN"),
                rs.getString("COD_ESTADO_OBSERVACION_SIN"),
                rs.getString("DESCRIPCION_ESTADO_SIN"),
                rs.getString("COD_ESTADO_FACTURA"),
                entero(rs, "COD_MOTIVO_ANULACION"),
                entero(rs, "CONTINGENCIA"));
    }

    private static String fecha(Date dia, String hora) {
        if (dia == null) return null;
        String reloj = hora == null || hora.isBlank() ? "00:00:00" : hora.trim();
        return dia.toLocalDate() + "T" + reloj;
    }

    private static Integer entero(ResultSet rs, String columna) throws SQLException {
        int valor = rs.getInt(columna);
        return rs.wasNull() ? null : valor;
    }
}
