package com.bga.facturacion_services;

import com.bga.facturacion_services.facturacion.infrastructure.log.RegistroLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FacturacionServicesApplication {

	public static void main(String[] args) {
		Logger log = LoggerFactory.getLogger(FacturacionServicesApplication.class);
		long inicio = System.nanoTime();
		try {
			var contexto = SpringApplication.run(FacturacionServicesApplication.class, args);
			RegistroLog.arranque(log, "Servicio iniciado en el puerto {} en {} ms",
					contexto.getEnvironment().getProperty("local.server.port", "desconocido"),
					(System.nanoTime() - inicio) / 1_000_000);
		} catch (RuntimeException | Error ex) {
			RegistroLog.critico(log, "El servicio no pudo iniciar", ex);
			// Termina sin relanzar, para que la traza sin filtrar no salga por consola.
			System.exit(1);
		}
	}

}
