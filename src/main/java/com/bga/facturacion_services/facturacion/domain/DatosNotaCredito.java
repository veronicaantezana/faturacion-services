package com.bga.facturacion_services.facturacion.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Datos de la factura original que exige el XSD de la nota crédito-débito. */
public record DatosNotaCredito(
        long numeroFacturaOriginal,
        String numeroAutorizacionCuf,
        OffsetDateTime fechaEmisionFactura,
        BigDecimal montoTotalOriginal,
        BigDecimal montoDescuentoCreditoDebito,
        BigDecimal montoTotalDevuelto,
        BigDecimal montoEfectivoCreditoDebito) {}
