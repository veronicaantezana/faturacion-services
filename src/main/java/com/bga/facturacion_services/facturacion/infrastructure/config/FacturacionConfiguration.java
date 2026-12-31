package com.bga.facturacion_services.facturacion.infrastructure.config;

import com.bga.facturacion_services.facturacion.application.*;
import com.bga.facturacion_services.facturacion.domain.*;
import com.bga.facturacion_services.facturacion.application.feel.DocumentoFeel;
import com.bga.facturacion_services.facturacion.application.feel.RegistroDocumentosFeel;
import com.bga.facturacion_services.facturacion.infrastructure.correo.CorreoPendienteJob;
import com.bga.facturacion_services.facturacion.infrastructure.correo.CorreoFacturaKafka;
import com.bga.facturacion_services.facturacion.infrastructure.correo.EstadoSinFiscal;
import com.bga.facturacion_services.facturacion.infrastructure.paquete.ContingenciaPaqueteJob;
import com.bga.facturacion_services.facturacion.infrastructure.paquete.LoteMasivoJob;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.ContingenciaPaqueteOracle;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.LoteMasivoOracle;
import com.bga.facturacion_services.facturacion.infrastructure.persistence.HistorialFacturaOracle;
import com.bga.facturacion_services.facturacion.infrastructure.provider.*;
import com.bga.facturacion_services.facturacion.infrastructure.provider.feel.ArmadorSobreFeel;
import com.fasterxml.jackson.databind.ObjectMapper;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import java.time.*;
import java.util.List;

@Configuration
public class FacturacionConfiguration {
    @Bean ReglaFactura compraVenta() { return new CompraVenta(); }
    @Bean ReglaFactura notaMonedaExtranjera() { return new NotaMonedaExtranjera(); }
    @Bean ReglaFactura sectorEducativo() { return new SectorEducativo(); }
    @Bean ReglaFactura entidadFinanciera() { return new EntidadFinanciera(); }
    @Bean ReglaFactura notaCreditoDebito() { return new NotaCreditoDebito(); }
    @Bean RegistroDocumentosFeel registroFeel(List<DocumentoFeel> documentos) { return new RegistroDocumentosFeel(documentos); }
    @Bean ArmadorSobreFeel armadorFeel(RegistroDocumentosFeel registro) { return new ArmadorSobreFeel(registro); }
    @Bean Clock reloj() { return Clock.system(ZoneId.of("America/La_Paz")); }
    @Bean Factura.Emisor emisor(
            @Value("${facturacion.emisor.nit}") String nit,
            @Value("${facturacion.emisor.razon-social}") String nombre,
            @Value("${facturacion.emisor.municipio}") String municipio,
            @Value("${facturacion.emisor.direccion}") String direccion,
            @Value("${facturacion.emisor.sucursal}") int sucursal,
            @Value("${facturacion.emisor.punto-venta}") int punto,
            @Value("${facturacion.emisor.telefono:}") String telefono) {
        return new Factura.Emisor(nit, nombre, municipio, direccion, sucursal, punto, telefono);
    }
    @Bean FeelVerificarDocumento verificarDocumentoFeel(RestClient feelRestClient, ObjectMapper json,
            @Value("${feel.base-url:}") String feelUrl) {
        return new FeelVerificarDocumento(feelRestClient, json, feelUrl);
    }
    @Bean VerificacionNit verificacionNit(RestClient feelRestClient, ObjectMapper json,
            @Value("${feel.base-url:}") String feelUrl) {
        return new FeelVerificarNit(feelRestClient, json, feelUrl);
    }
    @Bean CatalogoProductosFeel catalogoProductosFeel(RestClient feelRestClient, ObjectMapper json,
            @Value("${feel.base-url:}") String feelUrl,
            @Value("${facturacion.emisor.nit}") String nit) {
        return new CatalogoProductosFeel(feelRestClient, json, feelUrl, nit);
    }
    @Bean CatalogoParametrosFeel catalogoParametrosFeel(RestClient feelRestClient, ObjectMapper json,
            @Value("${feel.base-url:}") String feelUrl) {
        return new CatalogoParametrosFeel(feelRestClient, json, feelUrl);
    }
    @Bean CatalogoFeelConsulta catalogoFeelConsulta(CatalogoParametrosFeel parametros, CatalogoProductosFeel productos,
            ObjectMapper json) {
        return new CatalogoFeelConsulta(parametros, productos, json);
    }
    @Bean CufdFeel cufdFeel(RestClient feelRestClient, ObjectMapper json,
            @Value("${feel.base-url:}") String feelUrl) {
        return new CufdFeel(feelRestClient, json, feelUrl);
    }
    @Bean RestClient feelRestClient() {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(10));
        fabrica.setReadTimeout(Duration.ofSeconds(90));
        return RestClient.builder().requestFactory(fabrica).build();
    }
    @Bean ProveedorFacturacion proveedor(ObjectMapper json, RestClient feelRestClient, ArmadorSobreFeel armador,
            @Value("${facturacion.proveedor}") String proveedor,
            @Value("${facturacion.transporte}") String transporte,
            @Value("${facturacion.simulacion.escenario}") String escenario,
            @Value("${feel.base-url:}") String feelUrl,
            @Value("${feel.sincrono:true}") boolean feelSincrono,
            @Value("${facturacion.emisor.codigo-sistema-origen:}") String codigoSistema,
            @Value("${facturacion.emisor.codigo-tipo-factura:1}") int codigoTipoFactura) {
        if ("feel".equals(proveedor))
            return new FeelAdapter(json, new FeelClienteHttp(feelRestClient, feelUrl, feelSincrono), armador,
                    codigoSistema, codigoTipoFactura, feelSincrono);
        if (!"simulado".equals(transporte))
            throw new IllegalArgumentException("El transporte real de SIAT aun no esta implementado; use simulado o el proveedor feel");
        var simulador = new TransporteSimulado(escenario);
        return switch (proveedor) {
            case "siat" -> new SiatAdapter(simulador);
            case "tercero" -> new TerceroAdapter(json, simulador);
            default -> throw new IllegalArgumentException("Proveedor invalido: " + proveedor);
        };
    }
    @Bean NotificacionCorreoFactura correoFactura(ObjectMapper json,
            @Value("${facturacion.correo.habilitado:true}") boolean habilitado,
            @Value("${facturacion.correo.broker:}") String broker,
            @Value("${facturacion.correo.topic:}") String topic,
            @Value("${facturacion.correo.remitente:}") String remitente,
            @Value("${facturacion.correo.canal:2}") String canal,
            @Value("${facturacion.correo.asunto-emision:Factura Electronica}") String asuntoEmision,
            @Value("${facturacion.correo.asunto-anulacion:Factura Electronica anulada}") String asuntoAnulacion,
            @Qualifier("oracleAltaDataSource") ObjectProvider<DataSource> oracle) {
        DataSource ganadero = oracle.getIfAvailable();
        EstadoSinFiscal estadoSin = ganadero == null ? null : new EstadoSinFiscal(ganadero);
        return new CorreoFacturaKafka(json, habilitado, broker, topic, remitente, canal,
                asuntoEmision, asuntoAnulacion, estadoSin);
    }
    @Bean CorreoPendienteJob correoPendiente(MarcaCorreoEnviado marcas, HistorialFacturaOracle historial,
            NotificacionCorreoFactura correo, Clock clock,
            @Value("${facturacion.correo.worker.desde:}") String desde,
            @Value("${facturacion.correo.worker.dias:2}") int dias,
            @Value("${facturacion.correo.lote.habilitado:false}") boolean incluirLote,
            @Value("${facturacion.correo.worker.cantidad:50}") int cantidad) {
        return new CorreoPendienteJob(marcas, historial, correo, clock, desde, dias, incluirLote, cantidad);
    }
    @Bean ContingenciaPaqueteJob contingenciaPaquete(ObjectProvider<ContingenciaPaqueteOracle> paquetes,
            ProveedorFacturacion proveedor, AltaFacturaWeb altaOracle, AltaFacturaTerceros altaTerceros,
            @Value("${facturacion.paquete.cantidad:20}") int cantidad) {
        return new ContingenciaPaqueteJob(paquetes.getIfAvailable(), proveedor, altaOracle, altaTerceros, cantidad);
    }
    @Bean LoteMasivoJob loteMasivo(ObjectProvider<LoteMasivoOracle> lotes,
            ProveedorFacturacion proveedor, AltaFacturaWeb altaOracle, AltaFacturaTerceros altaTerceros,
            @Value("${facturacion.lote.cantidad:50}") int cantidad) {
        return new LoteMasivoJob(lotes.getIfAvailable(), proveedor, altaOracle, altaTerceros, cantidad);
    }
    @Bean EmitirFactura emitirFactura(List<ReglaFactura> reglas, FacturaStore store,
            ProveedorFacturacion proveedor, Factura.Emisor emisor, Clock clock, AltaFacturaWeb altaOracle,
            AltaFacturaTerceros altaTerceros, MapeoParametrosFeel mapeo) {
        return new EmitirFactura(reglas, store, proveedor, emisor, clock, altaOracle, altaTerceros, mapeo);
    }
}
