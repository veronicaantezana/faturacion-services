package com.bga.facturacion_services.facturacion.application;

public interface VerificacionNit {
    Resultado verificar(Consulta consulta);

    /** nitEmisor es la empresa configurada en FEEL. nitCliente es el NIT de Datos del cliente. */
    record Consulta(String nitEmisor, String nitCliente, int sucursal, int puntoVenta) {}

    record Resultado(boolean registrado, String mensaje) {}
}
