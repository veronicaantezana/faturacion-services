package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.domain.Factura;
import com.bga.facturacion_services.facturacion.domain.FeelMetadata;
import com.bga.facturacion_services.facturacion.domain.SolicitudFactura;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

/** Cuerpo que envía la pantalla de emisión del frontend. */
public record EmitirCompraVentaRequest(
        @NotNull @Min(0) Integer codigoSucursal,
        @NotNull @Min(0) Integer codigoPuntoVenta,
        @NotNull @Min(1) @Max(5) Integer codigoTipoDocumentoIdentidad,
        @NotBlank @Size(max = 30) String numeroDocumento,
        @Size(max = 10) String complemento,
        @NotBlank @Size(max = 250) String nombreRazonSocial,
        @Size(max = 120) String correoCliente,
        @Min(1) Integer codigoMetodoPago,
        @Size(max = 30) String numeroTarjeta,
        @Min(1) Integer codigoMoneda,
        @DecimalMin(value = "0", inclusive = false) BigDecimal tipoCambio,
        @DecimalMin("0") @Digits(integer = 14, fraction = 2) BigDecimal montoGiftCard,
        @DecimalMin("0") @Digits(integer = 14, fraction = 2) BigDecimal descuentoAdicional,
        Integer codigoExcepcion,
        @Size(max = 50) String cafc,
        @NotBlank @Size(max = 100) String usuario,
        Integer codigoDocumentoSector,
        @NotEmpty @Size(max = 500) List<@NotNull @Valid ItemCompraVenta> items,
        @Size(max = 30) String idDocFiscalErp,
        Boolean esLote,
        @Size(max = 30) String idLoteErp,
        Boolean ultFacturaLote,
        @DecimalMin("0") BigDecimal ingresoDiferenciaCambio,
        Integer codigoTipoOperacion,
        @DecimalMin(value = "0", inclusive = false) BigDecimal tipoCambioOficial,
        @Size(max = 10) String codigoMonedaCatalogo,
        @DecimalMin("0") @Digits(integer = 14, fraction = 2) BigDecimal montoTotalArrendamientoFinanciero,
        @Min(1) Long numeroFacturaOriginal,
        @Size(max = 100) String numeroAutorizacionCuf,
        @Size(max = 30) String fechaEmisionFactura,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 14, fraction = 2) BigDecimal montoTotalOriginal,
        @DecimalMin("0") @Digits(integer = 14, fraction = 2) BigDecimal montoDescuentoCreditoDebito,
        @Size(max = 50) String nombreEstudiante,
        @Size(max = 50) String periodoFacturado,
        @NotNull @Min(1) Long idEmpresa,
        @NotBlank @Size(max = 20) String nitEmisor,
        @NotBlank @Size(max = 250) String razonSocialEmisor,
        @Size(max = 100) String municipio,
        @Size(max = 250) String direccion,
        @Size(max = 30) String telefono,
        Boolean contingencia,
        @Size(max = 16) String eventoId,
        @Size(max = 19) String fechaEmisionContingencia,
        Boolean envioPaquete) {

    public record ItemCompraVenta(
            @NotBlank @Size(max = 50) String codigoProducto,
            @NotBlank @Size(max = 500) String descripcion,
            @Size(max = 20) String actividadEconomica,
            @NotNull @Min(1) Long codigoProductoSin,
            @NotNull @Min(1) Integer unidadMedida,
            String unidadMedidaDescripcion,
            @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 5) BigDecimal cantidad,
            @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 14, fraction = 2) BigDecimal precioUnitario,
            @DecimalMin("0") @Digits(integer = 14, fraction = 2) BigDecimal montoDescuento,
            @Size(max = 50) String numeroSerie,
            @Size(max = 50) String numeroImei) {}

    public SolicitudFactura toDomain() {
        int sector = codigoDocumentoSector == null ? 1 : codigoDocumentoSector;
        if (sector != 1 && sector != 9 && sector != 11 && sector != 15 && sector != 24)
            throw new IllegalArgumentException("Sectores soportados: 1 compra-venta, 9 nota moneda extranjera, 11 sector educativo, 15 entidad financiera y 24 nota credito-debito");
        int pago = codigoMetodoPago == null ? 0 : codigoMetodoPago;
        if (sector != 24 && pago < 1)
            throw new IllegalArgumentException("El metodo de pago es obligatorio");
        String tipo = switch (sector) {
            case 9 -> "NOTA_MONEDA_EXTRANJERA";
            case 11 -> "SECTOR_EDUCATIVO";
            case 15 -> "ENTIDAD_FINANCIERA";
            case 24 -> "NOTA_CREDITO_DEBITO";
            default -> "COMPRA_VENTA";
        };
        FeelMetadata feel = switch (sector) {
            case 9 -> FeelMetadata.notaMonedaExtranjera(idDocFiscalErp, Boolean.TRUE.equals(esLote), idLoteErp,
                    ingresoDiferenciaCambio, codigoTipoOperacion == null ? 2 : codigoTipoOperacion,
                    tipoCambioOficial, codigoMonedaCatalogo);
            case 11 -> FeelMetadata.sectorEducativo(nombreEstudiante, periodoFacturado);
            case 15 -> FeelMetadata.entidadFinanciera(montoTotalArrendamientoFinanciero);
            case 24 -> FeelMetadata.notaCreditoDebito(datosNota());
            default -> FeelMetadata.compraVenta();
        };
        if (Boolean.TRUE.equals(esLote) && (sector != 9 || ultFacturaLote != null)) {
            if (Boolean.TRUE.equals(contingencia))
                throw new IllegalArgumentException("El lote masivo no se envia junto con un evento significativo");
            String idLote = idLoteErp == null ? "" : idLoteErp.trim();
            if (idLote.isBlank() || "0".equals(idLote))
                throw new IllegalArgumentException("Falta el identificador del lote");
            feel = feel.conLote(true, idLote, Boolean.TRUE.equals(ultFacturaLote));
        }
        java.time.OffsetDateTime fechaContingencia = null;
        if (Boolean.TRUE.equals(contingencia)) {
            if (eventoId == null || !eventoId.trim().matches("[0-9]+"))
                throw new IllegalArgumentException("Falta el codigo del evento significativo");
            fechaContingencia = fechaDentroDelEvento();
            feel = feel.conEvento(eventoId.trim());
        }
        boolean paquete = Boolean.TRUE.equals(envioPaquete);
        if (paquete && !Boolean.TRUE.equals(contingencia))
            throw new IllegalArgumentException("El envio por paquete solo aplica a un evento significativo");
        if (paquete && Boolean.TRUE.equals(esLote))
            throw new IllegalArgumentException("El envio por paquete no se combina con el lote masivo");
        if (paquete) feel = feel.conPaquete(true);
        return new SolicitudFactura(tipo,
                new Factura.Cliente(codigoTipoDocumentoIdentidad, numeroDocumento.trim(), complemento, nombreRazonSocial.trim()),
                pago, usuario.trim(),
                items.stream().map(i -> new Factura.Item(i.codigoProducto().trim(), String.valueOf(i.codigoProductoSin()),
                        i.actividadEconomica() == null ? "" : i.actividadEconomica().trim(), i.descripcion().trim(),
                        i.unidadMedida(), i.cantidad(), i.precioUnitario(), i.montoDescuento(), i.numeroSerie(), i.numeroImei())).toList(),
                descuentoAdicional, codigoSucursal, codigoPuntoVenta, correoCliente,
                sector == 24 || pago != 2 ? numeroTarjeta : tarjetaDeDieciseisDigitos(numeroTarjeta),
                codigoMoneda, tipoCambio, montoGiftCard, codigoExcepcion, cafc, sector, feel,
                sector == 9 ? java.math.BigDecimal.ZERO.setScale(2) : null,
                nitEmisor, razonSocialEmisor, municipio, direccion, telefono, idEmpresa, fechaContingencia, paquete);
    }

    private java.time.OffsetDateTime fechaDentroDelEvento() {
        if (fechaEmisionContingencia == null || fechaEmisionContingencia.isBlank())
            throw new IllegalArgumentException("Falta la fecha de emision dentro del evento");
        String texto = fechaEmisionContingencia.trim();
        if (texto.length() == 16) texto = texto + ":00";
        try {
            return java.time.LocalDateTime.parse(texto).atOffset(java.time.ZoneOffset.ofHours(-4));
        } catch (java.time.format.DateTimeParseException ex) {
            throw new IllegalArgumentException("La fecha de emision de la contingencia es invalida");
        }
    }

    private com.bga.facturacion_services.facturacion.domain.DatosNotaCredito datosNota() {
        if (numeroFacturaOriginal == null || numeroAutorizacionCuf == null || numeroAutorizacionCuf.isBlank()
                || fechaEmisionFactura == null || fechaEmisionFactura.isBlank() || montoTotalOriginal == null)
            throw new IllegalArgumentException("Falta el numero, el CUF, la fecha o el monto de la factura original");
        String texto = fechaEmisionFactura.trim();
        if (texto.length() == 16) texto = texto + ":00";
        java.time.OffsetDateTime fecha;
        try {
            fecha = texto.length() == 19
                    ? java.time.LocalDateTime.parse(texto).atOffset(java.time.ZoneOffset.ofHours(-4))
                    : java.time.OffsetDateTime.parse(texto);
        } catch (java.time.format.DateTimeParseException ex) {
            throw new IllegalArgumentException("La fecha de la factura original es invalida");
        }
        return new com.bga.facturacion_services.facturacion.domain.DatosNotaCredito(
                numeroFacturaOriginal, numeroAutorizacionCuf.trim(), fecha, montoTotalOriginal,
                montoDescuentoCreditoDebito, null, null);
    }

    private static String tarjetaDeDieciseisDigitos(String valor) {
        String digitos = valor == null ? "" : valor.replace(" ", "");
        if (digitos.length() == 8 && digitos.chars().allMatch(Character::isDigit))
            digitos = digitos.substring(0, 4) + "00000000" + digitos.substring(4);
        if (digitos.length() != 16 || !digitos.chars().allMatch(Character::isDigit))
            throw new IllegalArgumentException(
                    "La tarjeta debe tener 16 digitos: los 4 primeros, ocho ceros y los 4 ultimos. Ejemplo: 4567000000001234.");
        return digitos;
    }
}
