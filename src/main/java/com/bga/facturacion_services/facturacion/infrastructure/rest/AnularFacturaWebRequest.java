package com.bga.facturacion_services.facturacion.infrastructure.rest;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AnularFacturaWebRequest(@NotNull @Min(1) Integer codigoMotivo, String origen) {}
