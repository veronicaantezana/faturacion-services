package com.bga.facturacion_services.facturacion.application.puntoventa;

import com.bga.facturacion_services.facturacion.application.RegistrarEmpresa;
import com.bga.facturacion_services.facturacion.infrastructure.provider.CufdFeel;
import com.bga.facturacion_services.facturacion.infrastructure.provider.CufdFeel.CufdFeelRespuesta;
import com.bga.facturacion_services.facturacion.infrastructure.rest.EmpresaResponse;
import org.springframework.stereotype.Service;

@Service
public class ConsultaCufdPunto {
    private final RegistrarPuntoVenta puntos;
    private final RegistrarEmpresa empresas;
    private final CufdFeel cufdFeel;

    public ConsultaCufdPunto(RegistrarPuntoVenta puntos, RegistrarEmpresa empresas, CufdFeel cufdFeel) {
        this.puntos = puntos;
        this.empresas = empresas;
        this.cufdFeel = cufdFeel;
    }

    public CufdPuntoResultado obtener(long idPos) {
        PuntoVenta punto = buscar(idPos);
        CufdFeelRespuesta feel = cufdFeel.obtener(nit(punto), sucursal(punto), punto.pos());
        return resultado("obtener", punto, null, feel);
    }

    public CufdPuntoResultado renovar(long idPos) {
        PuntoVenta punto = buscar(idPos);
        String codigoSistema = codigoSistema(punto);
        CufdFeelRespuesta feel = cufdFeel.renovar(nit(punto), sucursal(punto), punto.pos(), codigoSistema);
        return resultado("renovar", punto, codigoSistema, feel);
    }

    private PuntoVenta buscar(long idPos) {
        return puntos.listar().stream()
                .filter(fila -> fila.idPos() == idPos)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No existe el punto de venta " + idPos));
    }

    private static String nit(PuntoVenta punto) {
        String nit = punto.nitEmpresa() == null ? "" : punto.nitEmpresa().trim();
        if (nit.isBlank()) throw new IllegalArgumentException("El punto de venta no tiene NIT de empresa");
        return nit;
    }

    private static long sucursal(PuntoVenta punto) {
        if (punto.sucursalSin() == null)
            throw new IllegalArgumentException("El punto de venta no tiene sucursal SIN");
        return punto.sucursalSin();
    }

    private String codigoSistema(PuntoVenta punto) {
        if (punto.idEmpresa() == null)
            throw new IllegalArgumentException("El punto de venta no tiene empresa");
        EmpresaResponse empresa = empresas.listar().stream()
                .filter(fila -> fila.idEmpresa() != null && fila.idEmpresa() == punto.idEmpresa())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No existe la empresa " + punto.idEmpresa()));
        String codigo = empresa.codigoSistema() == null ? "" : empresa.codigoSistema().trim();
        if (codigo.isBlank())
            throw new IllegalArgumentException("La empresa no tiene codigo de sistema para renovar el CUFD");
        return codigo;
    }

    private static CufdPuntoResultado resultado(String accion, PuntoVenta punto, String codigoSistema,
            CufdFeelRespuesta feel) {
        return new CufdPuntoResultado(
                accion,
                punto.idPos(),
                punto.nitEmpresa(),
                punto.sucursalSin(),
                punto.pos(),
                codigoSistema,
                feel.codRespuesta(),
                feel.txtRespuesta(),
                feel.filas());
    }

    public record CufdPuntoResultado(
            String accion,
            long idPos,
            String nitEmpresa,
            Integer sucursal,
            int pos,
            String codigoSistema,
            String codRespuesta,
            String txtRespuesta,
            java.util.List<CufdFeel.CufdFeelFila> filas) {}
}
