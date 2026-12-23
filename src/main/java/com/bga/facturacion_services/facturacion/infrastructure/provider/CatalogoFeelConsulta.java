package com.bga.facturacion_services.facturacion.infrastructure.provider;

import com.bga.facturacion_services.facturacion.infrastructure.provider.CatalogoProductosFeel.CatalogoNoDisponible;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;

/** Consulta en FEEL el catalogo que FEEL ya tiene para el NIT de la empresa. */
public final class CatalogoFeelConsulta {
    private final CatalogoParametrosFeel parametros;
    private final CatalogoProductosFeel productos;
    private final ObjectMapper json;

    public CatalogoFeelConsulta(CatalogoParametrosFeel parametros, CatalogoProductosFeel productos, ObjectMapper json) {
        this.parametros = parametros;
        this.productos = productos;
        this.json = json;
    }

    public List<CatalogoDefinido> catalogos() {
        return List.of(
                new CatalogoDefinido("actividades", "Actividades Economicas (CAEB)", "listarProductos", null,
                        "FEEL no publica un catalogo aparte de actividades. Esta lista sale de los productos que FEEL devuelve para el NIT."),
                new CatalogoDefinido("productos-sin", "Lista de Productos y Servicios SIN", "listarProductos", null,
                        "Productos homologados que FEEL tiene para el NIT."),
                new CatalogoDefinido("leyendas", "Leyendas de Facturas (Ley N 453)", "listarParametros", "INVOICE_LEGEND",
                        "Leyendas que FEEL tiene para el NIT."),
                new CatalogoDefinido("tipos-documento", "Tipos de Documento de Identidad", "listarParametros",
                        "TIPO_DOCUMENTO_IDENTIDAD", "Tipos de documento que FEEL tiene para el NIT."),
                new CatalogoDefinido("metodos-pago", "Tipos de Metodo de Pago", "listarParametros", "METODO_PAGO",
                        "Metodos de pago que FEEL tiene para el NIT."),
                new CatalogoDefinido("unidades-medida", "Unidades de Medida", null, null,
                        "listarParametros no incluye un nombre de parametro para unidad de medida."),
                new CatalogoDefinido("eventos-significativos", "Motivos de Eventos Significativos (Contingencia)", "listarParametros",
                        "EVENTOS_SIGNIFICATIVOS", "Motivos de contingencia que FEEL tiene para el NIT."),
                new CatalogoDefinido("motivos-anulacion", "Motivos de Anulacion", "listarParametros", "MOTIVO_ANULACION",
                        "Motivos de anulacion que FEEL tiene para el NIT."),
                new CatalogoDefinido("tipos-factura", "Tipos de Factura", "listarParametros", "TIPO_FACTURA",
                        "Tipos de factura que FEEL tiene para el NIT."),
                new CatalogoDefinido("mensajes-servicio", "Mensajes de Servicios", "listarParametros", "MESSAGES_LIST",
                        "Mensajes de servicio que FEEL tiene para el NIT."),
                new CatalogoDefinido("paises-origen", "Paises de Origen", "listarParametros", "PAIS_ORIGEN",
                        "Paises de origen que FEEL tiene para el NIT."),
                new CatalogoDefinido("documentos-sector", "Tipos de Documento Sector", "listarParametros",
                        "TIPO_DOCUMENTO_SECTOR", "Documentos sector que FEEL tiene para el NIT."),
                new CatalogoDefinido("tipos-emision", "Tipos de Emision", "listarParametros", "TIPO_EMISION",
                        "Tipos de emision que FEEL tiene para el NIT.")
        );
    }

    public CatalogoConsultado consultar(String nit, String catalogoId) {
        CatalogoDefinido catalogo = catalogos().stream()
                .filter(item -> item.id().equals(catalogoId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Ese catalogo no esta en la pantalla"));
        if (catalogo.servicioFeel() == null) {
            return new CatalogoConsultado(catalogo.id(), catalogo.nombre(), catalogo.servicioFeel(), catalogo.parametro(),
                    nit, 0, List.of(), catalogo.descripcion());
        }
        try {
            List<FilaCatalogo> filas = "listarProductos".equals(catalogo.servicioFeel())
                    ? filasProducto(nit, "actividades".equals(catalogo.id()))
                    : filasParametro(nit, catalogo.parametro());
            return new CatalogoConsultado(catalogo.id(), catalogo.nombre(), catalogo.servicioFeel(), catalogo.parametro(),
                    nit, filas.size(), filas, null);
        } catch (CatalogoNoDisponible ex) {
            return new CatalogoConsultado(catalogo.id(), catalogo.nombre(), catalogo.servicioFeel(), catalogo.parametro(),
                    nit, 0, List.of(), ex.getMessage());
        }
    }

    private List<FilaCatalogo> filasParametro(String nit, String parametro) {
        String cuerpo = parametros.consultar(nit, parametro);
        JsonNode raiz = leer(cuerpo);
        exigirExito(raiz, parametro);
        JsonNode lista = raiz.get("list");
        if (lista == null || !lista.isArray()) return List.of();
        var filas = new ArrayList<FilaCatalogo>();
        for (JsonNode item : lista) {
            filas.add(new FilaCatalogo(
                    texto(item.get("codigoSin")),
                    texto(item.get("codigoERP")),
                    texto(item.get("descripcion")),
                    texto(item.get("codigoActividad")),
                    texto(item.get("parametro"))
            ));
        }
        return filas;
    }

    private List<FilaCatalogo> filasProducto(String nit, boolean actividades) {
        JsonNode raiz = leer(productos.consultar(nit));
        exigirExito(raiz, "listarProductos");
        JsonNode lista = raiz.get("list");
        if (lista == null || !lista.isArray()) return List.of();
        var filas = new ArrayList<FilaCatalogo>();
        for (JsonNode item : lista) {
            String actividad = texto(item.get("codigoActividad"));
            if (actividades && actividad.isBlank()) continue;
            filas.add(new FilaCatalogo(
                    texto(item.get("codigoSin")),
                    texto(item.get("codigoERP")),
                    texto(item.get("descripcion")),
                    actividad,
                    actividades ? "ACTIVIDAD" : "PRODUCTO"
            ));
        }
        return filas;
    }

    private JsonNode leer(String cuerpo) {
        try {
            return json.readTree(cuerpo == null ? "" : cuerpo);
        } catch (Exception ex) {
            throw new CatalogoNoDisponible("FEEL devolvio un catalogo que no es JSON");
        }
    }

    private static void exigirExito(JsonNode raiz, String parametro) {
        JsonNode respuesta = raiz.get("respuesta");
        String codigo = texto(respuesta == null ? null : respuesta.get("codRespuesta"));
        if ("0".equals(codigo)) return;
        String detalle = texto(respuesta == null ? null : respuesta.get("txtRespuesta"));
        throw new CatalogoNoDisponible(detalle.isBlank() ? "FEEL rechazo el catalogo " + parametro : "FEEL: " + detalle);
    }

    private static String texto(JsonNode nodo) {
        if (nodo == null || nodo.isNull()) return "";
        return nodo.asText("").trim();
    }

    public record CatalogoDefinido(String id, String nombre, String servicioFeel, String parametro, String descripcion) {}

    public record FilaCatalogo(String codigoSin, String codigoErp, String descripcion, String codigoActividad,
                               String parametro) {}

    public record CatalogoConsultado(String id, String nombre, String servicioFeel, String parametro, String nit,
                                     int cantidadRegistros, List<FilaCatalogo> items, String error) {}
}
