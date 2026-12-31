package com.bga.facturacion_services.facturacion.domain;

import java.math.BigDecimal;

/** Parametros de envio y campos extra que dependen del tipo de documento fiscal. */
public record FeelMetadata(
        int codigoTipoFactura,
        String idDocFiscalErp,
        boolean esLote,
        String idLoteErp,
        boolean ultFacturaLote,
        String eventoId,
        Long numeroFacturaCabecera,
        BigDecimal ingresoDiferenciaCambio,
        Integer codigoTipoOperacion,
        BigDecimal tipoCambioOficial,
        String codigoMonedaCatalogo,
        String codigoMetodoPagoErp,
        BigDecimal montoTotalArrendamientoFinanciero,
        DatosNotaCredito notaCreditoDebito,
        String nombreEstudiante,
        String periodoFacturado,
        boolean envioPaquete) {

  public static FeelMetadata compraVenta() {
    return new FeelMetadata(1, null, false, "0", false, null, null, null, null, null, null, null, null, null, null, null, false);
  }

  public static FeelMetadata notaMonedaExtranjera(
          String idDocFiscalErp,
          boolean esLote,
          String idLoteErp,
          BigDecimal ingresoDiferenciaCambio,
          int codigoTipoOperacion,
          BigDecimal tipoCambioOficial,
          String codigoMonedaCatalogo) {
        String lote = idLoteErp == null || idLoteErp.isBlank() ? "0" : idLoteErp.trim();
        return new FeelMetadata(
            2,
            idDocFiscalErp,
            esLote,
            lote,
            false,
            "",
            0L,
            ingresoDiferenciaCambio,
            codigoTipoOperacion,
            tipoCambioOficial,
            codigoMonedaCatalogo,
            null,
            null,
            null,
            null,
            null,
            false);
  }

  public static FeelMetadata entidadFinanciera(BigDecimal montoTotalArrendamientoFinanciero) {
    return new FeelMetadata(1, null, false, "0", false, null, null, null, null, null, null, null,
            montoTotalArrendamientoFinanciero, null, null, null, false);
  }

  /** Sector 11. El 11 viaja en codigoDocumentoSector. El tipo de factura del sobre sigue en 1. */
  public static FeelMetadata sectorEducativo(String nombreEstudiante, String periodoFacturado) {
    return new FeelMetadata(1, null, false, "0", false, null, null, null, null, null, null, null, null, null,
            nombreEstudiante, periodoFacturado, false);
  }

  /** El 3 es el tipo de factura documento de ajuste. El 24 viaja en codigoDocumentoSector. */
  public static FeelMetadata notaCreditoDebito(DatosNotaCredito nota) {
    return new FeelMetadata(3, null, false, "0", false, null, null, null, null, null, null, null, null, nota, null, null, false);
  }

  public FeelMetadata conEvento(String evento) {
    return new FeelMetadata(codigoTipoFactura, idDocFiscalErp, esLote, idLoteErp, ultFacturaLote, evento,
            numeroFacturaCabecera, ingresoDiferenciaCambio, codigoTipoOperacion, tipoCambioOficial,
            codigoMonedaCatalogo, codigoMetodoPagoErp, montoTotalArrendamientoFinanciero, notaCreditoDebito,
            nombreEstudiante, periodoFacturado, envioPaquete);
  }

  public FeelMetadata conLote(boolean lote, String idLote, boolean ultima) {
    String id = idLote == null || idLote.isBlank() ? "0" : idLote.trim();
    return new FeelMetadata(codigoTipoFactura, idDocFiscalErp, lote, lote ? id : "0", lote && ultima, eventoId,
            numeroFacturaCabecera, ingresoDiferenciaCambio, codigoTipoOperacion, tipoCambioOficial,
            codigoMonedaCatalogo, codigoMetodoPagoErp, montoTotalArrendamientoFinanciero, notaCreditoDebito,
            nombreEstudiante, periodoFacturado, envioPaquete);
  }

  public FeelMetadata conIdDocFiscalErp(String id) {
    return new FeelMetadata(codigoTipoFactura, id, esLote, idLoteErp, ultFacturaLote, eventoId,
            numeroFacturaCabecera, ingresoDiferenciaCambio, codigoTipoOperacion, tipoCambioOficial,
            codigoMonedaCatalogo, codigoMetodoPagoErp, montoTotalArrendamientoFinanciero, notaCreditoDebito,
            nombreEstudiante, periodoFacturado, envioPaquete);
  }

  public FeelMetadata conCodigosErp(String moneda, String metodoPago) {
    return new FeelMetadata(codigoTipoFactura, idDocFiscalErp, esLote, idLoteErp, ultFacturaLote, eventoId,
            numeroFacturaCabecera, ingresoDiferenciaCambio, codigoTipoOperacion, tipoCambioOficial,
            moneda, metodoPago, montoTotalArrendamientoFinanciero, notaCreditoDebito,
            nombreEstudiante, periodoFacturado, envioPaquete);
  }

  public FeelMetadata conPaquete(boolean paquete) {
    return new FeelMetadata(codigoTipoFactura, idDocFiscalErp, esLote, idLoteErp, ultFacturaLote, eventoId,
            numeroFacturaCabecera, ingresoDiferenciaCambio, codigoTipoOperacion, tipoCambioOficial,
            codigoMonedaCatalogo, codigoMetodoPagoErp, montoTotalArrendamientoFinanciero, notaCreditoDebito,
            nombreEstudiante, periodoFacturado, paquete);
  }

  /** Conserva evento, lote y paquete cuando el sector arma de nuevo los metadatos. */
  public FeelMetadata conEnvioDe(FeelMetadata origen) {
    if (origen == null) return this;
    FeelMetadata feel = this;
    if (origen.esLote()) feel = feel.conLote(true, origen.idLoteErp(), origen.ultFacturaLote());
    if (origen.eventoId() != null && !origen.eventoId().isBlank()) feel = feel.conEvento(origen.eventoId());
    if (origen.envioPaquete()) feel = feel.conPaquete(true);
    return feel;
  }

  public int codigoTipoFactura(int porDefecto) {
    return codigoTipoFactura > 0 ? codigoTipoFactura : porDefecto;
  }

  public String idDocFiscalErp(long numeroFactura) {
    if (idDocFiscalErp != null && !idDocFiscalErp.isBlank()) return idDocFiscalErp.trim();
    return String.valueOf(numeroFactura);
  }

  public Object numeroFacturaEnCabecera(long numeroFactura) {
    if (numeroFacturaCabecera != null) return numeroFacturaCabecera;
    return numeroFactura;
  }
}
