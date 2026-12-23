package com.bga.facturacion_services;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FacturacionServicesApplication {

	public static void main(String[] args) {
		SpringApplication.run(FacturacionServicesApplication.class, args);
	}

}
