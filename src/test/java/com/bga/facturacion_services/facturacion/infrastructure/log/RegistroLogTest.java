package com.bga.facturacion_services.facturacion.infrastructure.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.logging.LoggingInitializationContext;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegistroLogTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private Logger log;
    private ListAppender<ILoggingEvent> eventos;

    @BeforeEach
    void preparar() {
        log = (Logger) LoggerFactory.getLogger(RegistroLogTest.class);
        log.setLevel(Level.DEBUG);
        log.setAdditive(false);
        eventos = new ListAppender<>() {
            @Override
            protected void append(ILoggingEvent evento) {
                evento.getCallerData();
                evento.prepareForDeferredProcessing();
                super.append(evento);
            }
        };
        eventos.start();
        log.addAppender(eventos);
    }

    @AfterEach
    void limpiar() {
        log.detachAppender(eventos);
        log.setAdditive(true);
        RegistroLog.cerrarCorrelacion();
    }

    @Test
    void elEventoTieneLosCamposDelInstructivo() throws Exception {
        String id = RegistroLog.iniciarCorrelacion();
        log.info("Factura CI 19756346 solicitud 19765418 enviada a FEEL");
        JsonNode evento = leer(0, "America/La_Paz");

        assertThat(evento.fieldNames()).toIterable()
                .containsExactly("TimeStamp", "Level", "CorrelationId", "Component", "Data");
        assertThat(evento.get("TimeStamp").asText()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}-04:00");
        assertThat(evento.get("Level").asText()).isEqualTo("INFO");
        assertThat(evento.get("CorrelationId").asText()).isEqualTo(id);
        assertThat(evento.get("Component").asText()).isEqualTo("facturacion-services");
        JsonNode datos = evento.get("Data");
        assertThat(datos.fieldNames()).toIterable().containsExactly("Runtime", "Message", "Method", "StackTrace");
        assertThat(datos.get("Runtime").asText()).startsWith("Java ");
        assertThat(datos.get("Message").asText()).isEqualTo("Factura CI 19756346 solicitud 19765418 enviada a FEEL");
        assertThat(datos.get("Method").asText()).isEqualTo("RegistroLogTest.elEventoTieneLosCamposDelInstructivo");
        assertThat(datos.get("StackTrace").isNull()).isTrue();
    }

    @Test
    void laZonaHorariaSePuedeCambiarAUtc() throws Exception {
        log.info("prueba");
        assertThat(leer(0, "UTC").get("TimeStamp").asText()).endsWith("Z");
        assertThat(SalidaLog.conZona("C:/logs/log.%d{yyyy-MM-dd}.txt", "UTC")).isEqualTo("C:/logs/log.%d{yyyy-MM-dd,UTC}.txt");
    }

    @Test
    void losNivelesUsanLosNombresDelInstructivo() throws Exception {
        log.debug("a");
        log.info("b");
        log.warn("c");
        log.error("d");
        RegistroLog.critico(log, "e", new IllegalStateException("x"));
        var niveles = List.of("DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL");
        for (int i = 0; i < niveles.size(); i++)
            assertThat(leer(i, "UTC").get("Level").asText()).isEqualTo(niveles.get(i));
        assertThat(leer(4, "UTC").at("/Data/Method").asText()).isEqualTo("RegistroLogTest.losNivelesUsanLosNombresDelInstructivo");
    }

    @Test
    void laTrazaEsUnObjetoSinElTextoDeLaExcepcion() throws Exception {
        var error = new IllegalStateException("Cliente Juan Perez", new SQLException("ORA-06550: dato 1028421024"));
        log.error("Fallo", error);
        JsonNode traza = leer(0, "UTC").at("/Data/StackTrace");
        assertThat(traza.get("Type").asText()).isEqualTo("java.lang.IllegalStateException");
        assertThat(traza.get("Code").asText()).isEqualTo("ORA-06550");
        assertThat(traza.get("Cause").asText()).isEqualTo("java.sql.SQLException");
        assertThat(traza.get("Frames").get(0).asText()).startsWith("RegistroLogTest.laTrazaEsUnObjetoSinElTextoDeLaExcepcion:");
        assertThat(traza.toString()).doesNotContain("Juan", "1028421024");
    }

    @Test
    void ocultaDatosSensibles() {
        String limpio = EnmascaradorLog.limpiar("Databases available at 'jdbc:oracle:thin:@//10.1.2.3:1521/PRUEBA'");
        assertThat(limpio).isEqualTo("Databases available at '[CONEXION]'");
        assertThat(EnmascaradorLog.limpiar("host 10.1.2.3:8080")).isEqualTo("host [IP]");
        assertThat(EnmascaradorLog.limpiar("POST http://10.1.2.3:8080/ws")).isEqualTo("POST [URL]");
        assertThat(EnmascaradorLog.limpiar("broker kafka.stg.ejemplo.com.bo:9094")).isEqualTo("broker [HOST]");
        assertThat(EnmascaradorLog.limpiar("a ana@ejemplo.com")).isEqualTo("a [CORREO]");
        assertThat(EnmascaradorLog.limpiar("en C:\\Users\\ana\\app")).isEqualTo("en [RUTA]");
        assertThat(EnmascaradorLog.limpiar("en /home/ana/app")).isEqualTo("en [RUTA]");
        assertThat(EnmascaradorLog.limpiar("Bearer abcdefgh12345")).isEqualTo("[TOKEN]");
        assertThat(EnmascaradorLog.limpiar("password=secreta")).isEqualTo("password=[SECRETO]");
        assertThat(EnmascaradorLog.limpiar("NIT 1028421024")).isEqualTo("NIT [OCULTO]");
        assertThat(EnmascaradorLog.limpiar("pago 4567000000001234")).isEqualTo("pago [OCULTO]");
        String normal = "Respuesta 500 en GET /api/v1/facturacion/facturas/web/{identificador}/pdf Duracion 120 ms";
        assertThat(EnmascaradorLog.limpiar(normal)).isEqualTo(normal);
    }

    @Test
    void extraeSoloCodigos() {
        assertThat(RegistroLog.codigo(new IllegalStateException("WEB032 No esta la solicitud"))).isEqualTo("WEB032");
        assertThat(RegistroLog.codigo(new IllegalStateException("-1400 sin valor"))).isEqualTo("ORA-01400");
        assertThat(RegistroLog.codigo(new IllegalStateException("FEEL respondio 503: texto"))).isEqualTo("HTTP-503");
        assertThat(RegistroLog.codigo(new IllegalStateException("otro"))).isEqualTo("sin codigo");
        assertThat(RegistroLog.codigoFeel("{\"respuesta\":{\"codRespuesta\":\"12\"}}", "")).isEqualTo("12");
        assertThat(RegistroLog.codigoFeel("{\"proceso\":{\"codigoRecepcion\":902}}", "")).isEqualTo("902");
    }

    @Test
    void laOperacionRegistraInicioYFin() throws Exception {
        RegistroLog.operacion(log, "emision", () -> 1, r -> new RegistroLog.Resultado(true, "Estado ACEPTADA"));
        assertThat(leer(0, "UTC").at("/Data/Message").asText()).isEqualTo("INICIO emision");
        assertThat(leer(0, "UTC").at("/Data/Method").asText()).isEqualTo("RegistroLogTest.laOperacionRegistraInicioYFin");
        assertThat(leer(1, "UTC").at("/Data/Message").asText()).startsWith("FIN emision Estado ACEPTADA Duracion ");
        assertThatThrownBy(() -> RegistroLog.operacion(log, "emision",
                () -> { throw new IllegalArgumentException("NIT 123456"); }, r -> null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(leer(3, "UTC").at("/Data/Message").asText()).contains("sin completar").doesNotContain("123456");
    }

    @Test
    void cadaPeticionRecibeSuCorrelacion() throws Exception {
        var respuesta = new MockHttpServletResponse();
        var dentro = new AtomicReference<String>();
        new FiltroCorrelacion().doFilter(new MockHttpServletRequest("GET", "/api/x"), respuesta,
                (p, r) -> dentro.set(MDC.get(RegistroLog.CORRELACION)));
        assertThat(UUID.fromString(dentro.get())).isNotNull();
        assertThat(respuesta.getHeader(FiltroCorrelacion.ENCABEZADO)).isEqualTo(dentro.get());
        assertThat(MDC.get(RegistroLog.CORRELACION)).isNull();
    }

    @Test
    void laConfiguracionEscribeEnArchivoOSoloEnConsola(@TempDir Path carpeta) throws Exception {
        Path archivo = archivoDeHoy(carpeta);
        LoggingSystem sistema = LoggingSystem.get(getClass().getClassLoader());
        var entorno = new MockEnvironment()
                .withProperty("facturacion.log.archivo", carpeta.resolve("log.%d{ddMMyyyy}.txt").toString())
                .withProperty("facturacion.log.dias", "30");
        try {
            cargar(sistema, entorno);
            LoggerFactory.getLogger("org.apache.kafka.clients.NetworkClient").warn("detalle interno");
            LoggerFactory.getLogger("com.bga.prueba").info("evento de prueba");
            List<String> lineas = Files.readAllLines(archivo);
            assertThat(lineas).hasSize(1);
            assertThat(JSON.readTree(lineas.get(0)).at("/Data/Message").asText()).isEqualTo("evento de prueba");
            assertThat(JSON.readTree(lineas.get(0)).at("/Data/Method").asText())
                    .isEqualTo("RegistroLogTest.laConfiguracionEscribeEnArchivoOSoloEnConsola");

            ((LoggerContext) LoggerFactory.getILoggerFactory()).reset();
            Files.delete(archivo);
            cargar(sistema, entorno.withProperty("facturacion.log.destino", "consola"));
            assertThat(archivo).doesNotExist();
        } finally {
            sistema.cleanUp();
            ((LoggerContext) LoggerFactory.getILoggerFactory()).reset();
        }
    }

    static class ContextoQueFalla {
        ContextoQueFalla() { throw new IllegalStateException("falla de prueba"); }
    }

    @Test
    void unArranqueFallidoQuedaComoCritical(@TempDir Path carpeta) throws Exception {
        Path archivo = archivoDeHoy(carpeta);
        var app = new org.springframework.boot.SpringApplication(ContextoQueFalla.class);
        app.setWebApplicationType(org.springframework.boot.WebApplicationType.NONE);
        app.setBannerMode(org.springframework.boot.Banner.Mode.OFF);
        try {
            try {
                app.run("--facturacion.log.archivo=" + carpeta.resolve("log.%d{ddMMyyyy}.txt"),
                        "--spring.main.log-startup-info=false");
            } catch (RuntimeException ex) {
                RegistroLog.critico(LoggerFactory.getLogger("com.bga.prueba"), "El servicio no pudo iniciar", ex);
            }
            List<String> lineas = Files.readAllLines(archivo);
            assertThat(lineas).anyMatch(l -> l.contains("\"Level\":\"CRITICAL\""));
            assertThat(lineas).noneMatch(l -> l.contains("Application run failed"));
        } finally {
            LoggingSystem.get(getClass().getClassLoader()).cleanUp();
            ((LoggerContext) LoggerFactory.getILoggerFactory()).reset();
        }
    }

    @Test
    void elFormatoDiaMesAnioRotaCadaDia() {
        var calendario = new ch.qos.logback.core.rolling.helper.RollingCalendar("ddMMyyyy");
        assertThat(calendario.getPeriodicityType().name()).isEqualTo("TOP_OF_DAY");
        assertThat(calendario.isCollisionFree()).isTrue();
    }

    private static Path archivoDeHoy(Path carpeta) {
        String hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/La_Paz"))
                .format(java.time.format.DateTimeFormatter.ofPattern("ddMMyyyy"));
        return carpeta.resolve("log." + hoy + ".txt");
    }

    private static void cargar(LoggingSystem sistema, MockEnvironment entorno) {
        sistema.cleanUp();
        sistema.beforeInitialize();
        sistema.initialize(new LoggingInitializationContext(entorno), "classpath:logback-spring.xml", null);
    }

    private JsonNode leer(int indice, String zona) throws Exception {
        var formato = new FormatoLogJson();
        formato.setZonaHoraria(zona);
        formato.start();
        return JSON.readTree(formato.doLayout(eventos.list.get(indice)));
    }
}
