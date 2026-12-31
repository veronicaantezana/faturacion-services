package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import com.bga.facturacion_services.facturacion.application.AltaFacturaTerceros;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;

/** Llama a GANADERO.SPR_REGISTRAR_FACTURA_TERCEROS y confirma antes de FEEL. */
public final class AltaFacturaTercerosOracle implements AltaFacturaTerceros {
    private static final String LLAMADA = "{ call GANADERO.SPR_REGISTRAR_FACTURA_TERCEROS("
            + "?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) }";
    private static final String GUARDAR_JSON = "{ call GANADERO.SPR_GUARDAR_JSON_PAQUETE_WEB(?,?,?,?,?) }";
    private static final String ACTUALIZAR =
            "{ call GANADERO.PKG_DFT_FACTURACION_TERCEROS.ACTUALIZAR_DATOS_FACTURA_ENVIADO(?,?,?,?) }";
    private final DataSource oracle;
    private final ObjectMapper json;
    private final String codigoSistemaOrigen;

    public AltaFacturaTercerosOracle(DataSource oracle, ObjectMapper json, String codigoSistemaOrigen) {
        this.oracle = oracle;
        this.json = json;
        this.codigoSistemaOrigen = codigoSistemaOrigen;
    }

    public Resultado registrar(Factura factura) {
        try (Connection conexion = oracle.getConnection()) {
            conexion.setAutoCommit(false);
            try (CallableStatement llamada = conexion.prepareCall(LLAMADA)) {
                cargar(llamada, factura);
                llamada.execute();
                long maestro = llamada.getLong(37);
                long solicitud = llamada.getLong(38);
                String codigo = llamada.getString(39);
                String descripcion = llamada.getString(40);
                if (!"COD000".equals(codigo)) {
                    conexion.rollback();
                    throw new Rechazo(codigo + (descripcion == null || descripcion.isBlank() ? "" : " " + descripcion));
                }
                conexion.commit();
                return new Resultado(maestro, solicitud);
            } catch (Rechazo ex) {
                throw ex;
            } catch (RuntimeException ex) {
                conexion.rollback();
                throw ex;
            }
        } catch (Rechazo ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo registrar la factura de terceros en Oracle. "
                    + "Compile GANADERO.SPR_REGISTRAR_FACTURA_TERCEROS.", ex);
        }
    }

    public void guardarJsonPaquete(Resultado alta, String jsonEnvio) {
        try (Connection conexion = oracle.getConnection()) {
            conexion.setAutoCommit(false);
            try (CallableStatement llamada = conexion.prepareCall(GUARDAR_JSON)) {
                llamada.setString(1, "DFT");
                llamada.setLong(2, alta.nroSolicitud());
                if (jsonEnvio == null || jsonEnvio.isBlank()) llamada.setNull(3, Types.CLOB);
                else llamada.setString(3, jsonEnvio);
                llamada.registerOutParameter(4, Types.VARCHAR);
                llamada.registerOutParameter(5, Types.VARCHAR);
                llamada.execute();
                String codigo = llamada.getString(4);
                String descripcion = llamada.getString(5);
                if (!"COD000".equals(codigo)) {
                    conexion.rollback();
                    throw new IllegalStateException(codigo + (descripcion == null || descripcion.isBlank() ? "" : " " + descripcion));
                }
                conexion.commit();
            } catch (RuntimeException ex) {
                conexion.rollback();
                throw ex;
            }
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo guardar el JSON del paquete. Compile GANADERO.SPR_GUARDAR_JSON_PAQUETE_WEB.", ex);
        }
    }

    public void guardarRespuestaFeel(Resultado alta, ResultadoEmision emision) {
        try (Connection conexion = oracle.getConnection()) {
            conexion.setAutoCommit(false);
            try (CallableStatement llamada = conexion.prepareCall(ACTUALIZAR)) {
                llamada.setLong(1, alta.nroSolicitud());
                clob(llamada, 2, emision.solicitud());
                clob(llamada, 3, emision.respuestaJson());
                llamada.registerOutParameter(4, Types.VARCHAR);
                llamada.execute();
                String codigo = llamada.getString(4);
                if (codigo != null && !codigo.isBlank() && !"COD000".equals(codigo)) {
                    conexion.rollback();
                    throw new IllegalStateException(codigo);
                }
                conexion.commit();
            } catch (RuntimeException ex) {
                conexion.rollback();
                throw ex;
            }
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo guardar la respuesta de FEEL en DFT_MAESTRO_COMPLEMENTO", ex);
        }
        if (emision.estado() == ResultadoEmision.Estado.CONTINGENCIA)
            marcarContingencia(alta.idMaestro());
    }

    private void marcarContingencia(long idMaestro) {
        try (Connection conexion = oracle.getConnection()) {
            conexion.setAutoCommit(false);
            try (CallableStatement llamada = conexion.prepareCall(
                    "{ call GANADERO.SPR_MARCAR_CONTINGENCIA_TERCEROS(?,?,?) }")) {
                llamada.setLong(1, idMaestro);
                llamada.registerOutParameter(2, Types.VARCHAR);
                llamada.registerOutParameter(3, Types.VARCHAR);
                llamada.execute();
                String codigo = llamada.getString(2);
                if (codigo != null && !codigo.isBlank() && !"COD000".equals(codigo)) {
                    conexion.rollback();
                    throw new IllegalStateException(codigo + " " + llamada.getString(3));
                }
                conexion.commit();
            } catch (RuntimeException ex) {
                conexion.rollback();
                throw ex;
            }
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "No se pudo marcar la contingencia del sector educativo. Compile GANADERO.SPR_MARCAR_CONTINGENCIA_TERCEROS.", ex);
        }
    }

    private void cargar(CallableStatement llamada, Factura factura) throws Exception {
        var emisor = factura.emisor();
        var cliente = factura.cliente();
        var venta = factura.venta();
        var feel = factura.feel();
        llamada.setLong(1, Long.parseLong(emisor.nit()));
        texto(llamada, 2, emisor.razonSocial());
        llamada.setInt(3, factura.codigoDocumentoSector());
        llamada.setInt(4, feel.codigoTipoFactura(1));
        llamada.setInt(5, emisor.sucursal());
        llamada.setInt(6, emisor.puntoVenta());
        texto(llamada, 7, emisor.municipio());
        texto(llamada, 8, emisor.telefono());
        texto(llamada, 9, cliente.razonSocial());
        texto(llamada, 10, codigoDocumento(cliente));
        texto(llamada, 11, cliente.documento());
        texto(llamada, 12, cliente.complemento());
        texto(llamada, 13, cliente.documento());
        texto(llamada, 14, feel.nombreEstudiante());
        texto(llamada, 15, feel.periodoFacturado());
        texto(llamada, 16, venta.correo());
        texto(llamada, 17, codigoMetodoPago(factura));
        numero(llamada, 18, venta.numeroTarjeta());
        texto(llamada, 19, codigoMoneda(factura));
        decimal(llamada, 20, venta.tipoCambio());
        decimal(llamada, 21, factura.descuentoAdicional());
        decimal(llamada, 22, factura.total());
        decimal(llamada, 23, venta.montoTotalMoneda());
        decimal(llamada, 24, factura.totalSujetoIva());
        if (venta.codigoExcepcion() == null) llamada.setInt(25, 0);
        else llamada.setInt(25, venta.codigoExcepcion());
        texto(llamada, 26, venta.cafc());
        llamada.setString(27, json.writeValueAsString(detalle(factura)));
        texto(llamada, 28, origen(emisor.codigoSistema()));
        texto(llamada, 29, factura.usuario());
        boolean paquete = factura.feel() != null && factura.feel().envioPaquete();
        boolean lote = factura.feel() != null && factura.feel().esLote();
        texto(llamada, 30, paquete ? "C" : lote ? "M" : "P");
        llamada.setInt(31, paquete ? 1 : 0);
        llamada.setLong(32, paquete ? evento(factura) : 0);
        if (paquete) texto(llamada, 33, fecha(factura));
        else llamada.setNull(33, Types.VARCHAR);
        llamada.setInt(34, lote ? 1 : 0);
        llamada.setLong(35, lote ? nroLote(factura) : 0);
        llamada.setInt(36, lote && factura.feel().ultFacturaLote() ? 1 : 0);
        llamada.registerOutParameter(37, Types.NUMERIC);
        llamada.registerOutParameter(38, Types.NUMERIC);
        llamada.registerOutParameter(39, Types.VARCHAR);
        llamada.registerOutParameter(40, Types.VARCHAR);
    }

    private static long nroLote(Factura factura) {
        String id = factura.feel() == null ? null : factura.feel().idLoteErp();
        if (id != null && id.trim().chars().allMatch(Character::isDigit)) return Long.parseLong(id.trim());
        return 0;
    }

    private static long evento(Factura factura) {
        String evento = factura.feel() == null ? null : factura.feel().eventoId();
        if (evento == null || !evento.trim().matches("[0-9]+"))
            throw new IllegalArgumentException("Falta el codigo del evento significativo");
        return Long.parseLong(evento.trim());
    }

    private static String fecha(Factura factura) {
        return factura.fecha().toLocalDateTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private String origen(String codigoSistema) {
        if (codigoSistema != null && !codigoSistema.isBlank()) return codigoSistema.trim();
        return codigoSistemaOrigen;
    }

    private static String codigoDocumento(Factura.Cliente cliente) {
        if (cliente.codigoDocumentoFeel() != null && !cliente.codigoDocumentoFeel().isBlank())
            return cliente.codigoDocumentoFeel().trim();
        return switch (cliente.tipoDocumento()) {
            case 1 -> "CI";
            case 2 -> "CIEPE";
            case 3 -> "PAS";
            case 4 -> "OTDPREECPJ";
            case 5 -> "NIT";
            default -> String.valueOf(cliente.tipoDocumento());
        };
    }

    private static String codigoMetodoPago(Factura factura) {
        String codigo = factura.feel().codigoMetodoPagoErp();
        if (codigo != null && !codigo.isBlank()) return codigo.trim();
        return String.valueOf(factura.metodoPago());
    }

    private static String codigoMoneda(Factura factura) {
        String catalogo = factura.feel().codigoMonedaCatalogo();
        if (catalogo != null && !catalogo.isBlank()) return catalogo.trim();
        return switch (factura.venta().codigoMoneda()) {
            case 1 -> "0";
            case 2 -> "2225";
            default -> String.valueOf(factura.venta().codigoMoneda());
        };
    }

    private java.util.List<Map<String, Object>> detalle(Factura factura) {
        var lineas = new ArrayList<Map<String, Object>>();
        for (var linea : factura.detalle()) {
            var item = new LinkedHashMap<String, Object>();
            item.put("actividadEconomica", linea.item().actividad());
            item.put("codigoProductoSin", linea.item().codigoSin());
            item.put("codigoProducto", linea.item().codigo());
            item.put("descripcion", linea.item().descripcion());
            item.put("cantidad", linea.item().cantidad());
            item.put("unidadMedida", linea.item().unidadMedida());
            item.put("precioUnitario", linea.item().precioUnitario());
            item.put("montoDescuento", linea.item().descuento() == null ? BigDecimal.ZERO : linea.item().descuento());
            item.put("subTotal", linea.subtotal());
            lineas.add(item);
        }
        return lineas;
    }

    private static void texto(CallableStatement llamada, int indice, String valor) throws Exception {
        if (valor == null || valor.isBlank()) llamada.setNull(indice, Types.VARCHAR);
        else llamada.setString(indice, valor.trim());
    }

    private static void clob(CallableStatement llamada, int indice, String valor) throws Exception {
        if (valor == null || valor.isBlank()) llamada.setNull(indice, Types.CLOB);
        else llamada.setString(indice, valor);
    }

    private static void decimal(CallableStatement llamada, int indice, BigDecimal valor) throws Exception {
        if (valor == null) llamada.setNull(indice, Types.NUMERIC);
        else llamada.setBigDecimal(indice, valor);
    }

    private static void numero(CallableStatement llamada, int indice, String valor) throws Exception {
        if (valor == null || !valor.chars().allMatch(Character::isDigit)) llamada.setLong(indice, 0);
        else llamada.setLong(indice, Long.parseLong(valor));
    }
}
