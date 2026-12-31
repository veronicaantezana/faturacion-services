package com.bga.facturacion_services.facturacion.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.bga.facturacion_services.facturacion.application.RegistroFactura;
import com.bga.facturacion_services.facturacion.application.ResultadoEmision;
import com.bga.facturacion_services.facturacion.application.feel.DocumentoFeel;
import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.domain.FeelMetadata;
import com.bga.facturacion_services.facturacion.infrastructure.pdf.FacturaPdf;
import com.bga.facturacion_services.facturacion.infrastructure.provider.feel.FeelCompraVentaDocumento;
import com.bga.facturacion_services.facturacion.infrastructure.provider.feel.FeelSectorEducativoDocumento;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Comprueba que el PDF armado desde el libro coincide con el de la factura emitida. */
class HistorialFacturaPdfTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String CUF = "465B929A432F7961584CDC45DDBDC91A64B9792D6599FDEBB3C77BF74";
    private static final String DIRECCION = "INSTALACIONES DEL CENTRO COMERCIAL VENTURA MALL, 4TO ANILLO, "
            + "CASI ESQ. AV. EQUIPETROL NIVEL 2 LOCALES 2 -4 -5 -6 4TO ANILLO Nro.: S/N Edif.: CENTRO COMERCIAL "
            + "VENTURA MALL Piso.: 2 Depto.: 2 -4 -5 -6 Zona/Barrio.: 2DE ABRIL UV 059A MZA 1";
    private static final String LEYENDA = "Ley 453: leyenda de prueba";
    private static final List<Factura.Linea> LINEAS = List.of(new Factura.Linea(
            new Factura.Item("P1", "99100", "620000", "Servicio de prueba", 58,
                    new BigDecimal("2"), new BigDecimal("100"), new BigDecimal("10")), new BigDecimal("190")));

    @Test
    void compraVentaRecuperaDescuentoTelefonoFechaYDireccionLarga() throws Exception {
        Factura emitida = emitida(1, FeelMetadata.compraVenta(), 1, "20", "0");
        String envio = envio(new FeelCompraVentaDocumento(), emitida);
        var fila = fila(emitida, envio, respuesta(envio, "facturaCompraVenta", "0"));

        RegistroFactura leida = HistorialFacturaOracle.registro(rs(fila), LINEAS, true, true);

        Factura f = leida.factura();
        assertThat(f.numero()).isEqualTo(26764);
        assertThat(f.descuentoAdicional()).isEqualByComparingTo("20");
        assertThat(f.fecha()).isEqualTo(emitida.fecha());
        assertThat(f.emisor().telefono()).isEqualTo("3173000");
        assertThat(f.emisor().direccion()).isEqualTo(DIRECCION);
        String texto = texto(leida);
        assertThat(texto).contains("190.00", "20.00", "170.00", "3173000", "29/12/2026 05:36 PM", LEYENDA);
        assertThat(texto).isEqualTo(texto(original(emitida, envio)));
    }

    @Test
    void sectorEducativoRecuperaGiftCard() throws Exception {
        Factura emitida = emitida(11, FeelMetadata.sectorEducativo("Estudiante", "Diciembre 2026"), 2, "20", "30");
        String envio = envio(new FeelSectorEducativoDocumento(), emitida);
        var fila = fila(emitida, envio, respuesta(envio, "facturaColegio", "0"));
        fila.put("CELULAR", "3173000");
        fila.put("DIRECCION_SUCURSAL_SIN", DIRECCION.substring(0, 200));
        fila.put("MONTO_DESCUENTO", new BigDecimal("20"));
        fila.put("NOMBRE_DEUDOR", "Estudiante");
        fila.put("PERIODO_FACTURADO", "Diciembre 2026");

        RegistroFactura leida = HistorialFacturaOracle.registro(rs(fila), LINEAS, true, true);

        assertThat(leida.factura().venta().montoGiftCard()).isEqualByComparingTo("30");
        String texto = texto(leida);
        assertThat(texto).contains("30.00", "140.00", "USD");
        assertThat(texto).isEqualTo(texto(original(emitida, envio)));
    }

    @Test
    void ignoraLaRespuestaRechazadaYToleraTextoInvalido() throws Exception {
        Factura emitida = emitida(1, FeelMetadata.compraVenta(), 1, "0", "0");
        String envio = envio(new FeelCompraVentaDocumento(), emitida);

        var rechazada = fila(emitida, envio, respuesta(envio, "facturaCompraVenta", "2014"));
        RegistroFactura leida = HistorialFacturaOracle.registro(rs(rechazada), LINEAS, true, true);
        assertThat(leida.factura().numero()).isEqualTo(19756396);
        assertThat(leida.emision().respuestaJson()).isNull();

        var invalida = fila(emitida, null, "No hubo respuesta de FEEL");
        leida = HistorialFacturaOracle.registro(rs(invalida), LINEAS, true, true);
        assertThat(leida.factura().descuentoAdicional()).isEqualByComparingTo("0");
        assertThat(leida.factura().fecha()).isEqualTo(OffsetDateTime.parse("2026-12-30T09:00:00-04:00"));
    }

    @Test
    void elDescuentoGuardadoEnLaColumnaTienePrioridad() throws Exception {
        Factura emitida = emitida(1, FeelMetadata.compraVenta(), 1, "20", "0");
        var fila = fila(emitida, envio(new FeelCompraVentaDocumento(), emitida), null);
        fila.put("MONTO_DESCUENTO", new BigDecimal("25"));

        Factura f = HistorialFacturaOracle.registro(rs(fila), LINEAS, true, true).factura();

        assertThat(f.descuentoAdicional()).isEqualByComparingTo("25");
    }

    @Test
    void laNotaUsaSuPropioNumero() {
        var datos = new DatosGuardadosFeel(null, "{\"respuesta\":{\"codRespuesta\":\"0\"},\"notaCreditoDebito\":"
                + "{\"cabecera\":{\"numeroNotaCreditoDebito\":2,\"numeroFactura\":26764}}}");
        assertThat(datos.numeroOficial(24, 99)).isEqualTo(2);
    }

    @Test
    void laBusquedaDeLaOriginalConservaLosDatosDelLibro() throws Exception {
        Factura emitida = emitida(1, FeelMetadata.compraVenta(), 1, "20", "0");
        var fila = fila(emitida, envio(new FeelCompraVentaDocumento(), emitida), null);
        fila.put("NRO_FACTURA_SIN", 26764L);

        Factura f = HistorialFacturaOracle.registro(rs(fila), LINEAS, false, true).factura();

        assertThat(f.descuentoAdicional()).isEqualByComparingTo("0");
        assertThat(f.fecha()).isEqualTo(OffsetDateTime.parse("2026-12-30T09:00:00-04:00"));
    }

    private static Factura emitida(int sector, FeelMetadata feel, int moneda, String descuento, String gift) {
        BigDecimal total = new BigDecimal("190").subtract(new BigDecimal(descuento));
        return new Factura(UUID.randomUUID(), 26764, "COMPRA_VENTA", OffsetDateTime.parse("2026-12-29T17:36:12-04:00"),
                new Factura.Emisor("1028421024", "Emisor de prueba", "Santa Cruz", DIRECCION, 59, 0, "3173000"),
                new Factura.Cliente(5, "987654", null, "Cliente de prueba"), 1, "web", LINEAS,
                new BigDecimal(descuento), total, total.subtract(new BigDecimal(gift)),
                new Factura.DatosVenta(moneda, BigDecimal.ONE, total, new BigDecimal(gift), null, null, null, "c@d.e"),
                sector, feel);
    }

    private static String envio(DocumentoFeel documento, Factura factura) throws Exception {
        var sobre = new HashMap<String, Object>();
        sobre.put("otroDocumento", null);
        sobre.put(documento.claveSobre(), documento.armar(factura));
        sobre.put("idDocFiscalERP", "100");
        return JSON.writeValueAsString(sobre);
    }

    private static String respuesta(String envio, String clave, String codigo) throws Exception {
        ObjectNode raiz = (ObjectNode) JSON.readTree(envio);
        raiz.putObject("respuesta").put("codRespuesta", codigo);
        ObjectNode cabecera = (ObjectNode) raiz.path(clave).path("cabecera");
        cabecera.put("numeroFactura", 26764);
        cabecera.put("leyenda", LEYENDA);
        return raiz.toString();
    }

    /** Fila como la deja el alta: sin telefono, sin descuento y sin direccion. */
    private static Map<String, Object> fila(Factura f, String envio, String respuesta) {
        var fila = new HashMap<String, Object>();
        fila.put("IDENTIFICADOR", 19756396L);
        fila.put("NRO_FACTURA_SIN", 0L);
        fila.put("MONTO_TOTAL", f.total());
        fila.put("MONTO_TOTAL_SUJETO_IVA", f.totalSujetoIva());
        fila.put("TIPO_CAMBIO", BigDecimal.ONE);
        fila.put("MONTO_TOTAL_MONEDA", f.total());
        fila.put("MONTO_DESCUENTO", BigDecimal.ZERO);
        fila.put("COD_MONEDA_SIN", f.venta().codigoMoneda());
        fila.put("COD_METODO_PAGO", 1);
        fila.put("COD_TIPO_DOCUMENTO_IDENTIDAD", 5);
        fila.put("COD_DOCUMENTO_SECTOR", f.codigoDocumentoSector());
        fila.put("SUCURSAL_SIN", 59);
        fila.put("COD_PUNTO_VENTA", 0);
        fila.put("CUF", CUF);
        fila.put("JSON_ENVIO", envio);
        fila.put("JSON_RESPUESTA", respuesta);
        fila.put("FECHA_CREACION", Date.valueOf("2026-12-30"));
        fila.put("HORA_CREACION", "09:00:00");
        fila.put("ID_DOC_FISCAL_FEEL", "14609978");
        fila.put("COD_ESTADO_FACTURA", "P");
        fila.put("NIT_EMISOR", "1028421024");
        fila.put("RAZON_SOCIAL_EMISOR", "Emisor de prueba");
        fila.put("MUNICIPIO_SIN", "Santa Cruz");
        fila.put("NUMERO_DOCUMENTO", "987654");
        fila.put("RAZON_SOCIAL_CLIENTE", "Cliente de prueba");
        fila.put("USUARIO", "web");
        fila.put("EMAIL", "c@d.e");
        return fila;
    }

    private static RegistroFactura original(Factura f, String envio) {
        return new RegistroFactura(f, new ResultadoEmision(ResultadoEmision.Estado.ACEPTADA, "feel", false,
                "14609978", null, "application/json", envio, CUF, null, "{\"leyenda\":\"" + LEYENDA + "\"}"));
    }

    private static String texto(RegistroFactura registro) throws Exception {
        var lector = new PdfReader(FacturaPdf.generar(registro));
        try {
            return new PdfTextExtractor(lector).getTextFromPage(1);
        } finally {
            lector.close();
        }
    }

    private static ResultSet rs(Map<String, Object> fila) {
        boolean[] nulo = {false};
        return (ResultSet) Proxy.newProxyInstance(ResultSet.class.getClassLoader(), new Class<?>[]{ResultSet.class},
                (proxy, metodo, args) -> {
                    if ("wasNull".equals(metodo.getName())) return nulo[0];
                    Object valor = fila.get((String) args[0]);
                    nulo[0] = valor == null;
                    return switch (metodo.getName()) {
                        case "getLong" -> valor == null ? 0L : ((Number) valor).longValue();
                        case "getInt" -> valor == null ? 0 : ((Number) valor).intValue();
                        case "getString" -> valor == null ? null : valor.toString();
                        default -> valor;
                    };
                });
    }
}
