package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.application.puntoventa.ConsultaCufdPunto;
import com.bga.facturacion_services.facturacion.application.puntoventa.ConsultaCufdPunto.CufdPuntoResultado;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/facturacion/puntos-venta")
public class CufdPuntoController {
    private final ConsultaCufdPunto cufd;

    public CufdPuntoController(ConsultaCufdPunto cufd) {
        this.cufd = cufd;
    }

    @PostMapping("/{idPos}/cufd/obtener")
    public CufdPuntoResultado obtener(@PathVariable long idPos) {
        return cufd.obtener(idPos);
    }

    @PostMapping("/{idPos}/cufd/renovar")
    public CufdPuntoResultado renovar(@PathVariable long idPos) {
        return cufd.renovar(idPos);
    }
}
