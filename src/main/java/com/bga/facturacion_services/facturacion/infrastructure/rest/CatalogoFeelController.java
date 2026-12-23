package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.infrastructure.provider.CatalogoFeelConsulta;
import com.bga.facturacion_services.facturacion.infrastructure.provider.CatalogoFeelConsulta.CatalogoConsultado;
import com.bga.facturacion_services.facturacion.infrastructure.provider.CatalogoFeelConsulta.CatalogoDefinido;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/facturacion/catalogos")
public class CatalogoFeelController {
    private final CatalogoFeelConsulta catalogos;

    public CatalogoFeelController(CatalogoFeelConsulta catalogos) {
        this.catalogos = catalogos;
    }

    @GetMapping
    public List<CatalogoDefinido> listar() {
        return catalogos.catalogos();
    }

    @PostMapping("/sincronizar")
    public List<CatalogoConsultado> sincronizar(@RequestBody SolicitudCatalogo solicitud) {
        String nit = solicitud == null || solicitud.nit() == null ? "" : solicitud.nit().trim();
        if (nit.isBlank()) throw new IllegalArgumentException("Seleccione la empresa antes de sincronizar.");
        String catalogoId = solicitud.catalogoId() == null ? "" : solicitud.catalogoId().trim();
        if (catalogoId.isBlank()) {
            return catalogos.catalogos().stream().map(item -> catalogos.consultar(nit, item.id())).toList();
        }
        return List.of(catalogos.consultar(nit, catalogoId));
    }

    public record SolicitudCatalogo(String nit, String catalogoId) {}
}
