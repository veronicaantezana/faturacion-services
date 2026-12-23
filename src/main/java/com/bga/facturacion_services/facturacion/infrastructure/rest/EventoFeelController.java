package com.bga.facturacion_services.facturacion.infrastructure.rest;

import com.bga.facturacion_services.facturacion.infrastructure.persistence.EventoFeelOracle;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/facturacion/eventos")
public class EventoFeelController {
    private final EventoFeelOracle eventos;

    public EventoFeelController(EventoFeelOracle eventos) {
        this.eventos = eventos;
    }

    @GetMapping
    public PaginaEventosFeel listar(
            @RequestParam(required = false) String texto,
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "10") int tamano) {
        return eventos.listar(texto, pagina, tamano);
    }

    @GetMapping("/{idEvento}/facturas")
    public List<FacturaEventoFeelResponse> facturas(@PathVariable long idEvento) {
        return eventos.facturas(idEvento);
    }
}
