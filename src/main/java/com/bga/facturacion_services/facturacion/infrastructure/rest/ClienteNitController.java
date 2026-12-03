package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.application.VerificacionNit;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/facturacion/clientes")
public class ClienteNitController {
    private final VerificacionNit verificacion;

    public ClienteNitController(VerificacionNit verificacion) {
        this.verificacion = verificacion;
    }

    @GetMapping("/nit")
    public VerificacionNit.Resultado verificar(
            @RequestParam String nit,
            @RequestParam String numero,
            @RequestParam int sucursal,
            @RequestParam(defaultValue = "0") int pos) {
        return verificacion.verificar(new VerificacionNit.Consulta(nit, numero, sucursal, pos));
    }
}
