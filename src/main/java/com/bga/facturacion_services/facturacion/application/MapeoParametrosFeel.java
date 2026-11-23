package com.bga.facturacion_services.facturacion.application;

import java.util.List;

/** Codigos que FEEL tiene mapeados para una empresa en FACTURACION.F_MAPEO_PARAM. */
public interface MapeoParametrosFeel {
    Codigos consultar(long idEmpresa, int tipoDocumento, int metodoPago, int moneda);

    /** La nota crédito-débito no lleva método de pago ni moneda. */
    default Codigos consultarDocumento(long idEmpresa, int tipoDocumento) {
        throw new UnsupportedOperationException("El mapeo no resuelve solo el documento");
    }

    default List<MetodoPagoMapeado> listarMetodosPago(long idEmpresa) {
        return List.of();
    }

    record Codigos(String tipoDocumento, String metodoPago, String moneda, String codigoSistema) {}

    record MetodoPagoMapeado(int codigo, String descripcion) {}
}
