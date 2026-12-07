package org.example.ishtirak.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point of the Ishtirak server: a REST API over PostgreSQL for a neighbourhood
 * generator subscription business. Each request goes controller -> service -> repository; the
 * request/response DTOs are records shared with the JavaFX client through the common module.
 */
@SpringBootApplication
public class IshtirakApplication {

	/**
	 * Starts the embedded web server; Flyway creates or migrates the database schema at startup.
	 *
	 * @param args command-line arguments, passed on to Spring Boot
	 */
	public static void main(String[] args) {
		SpringApplication.run(IshtirakApplication.class, args);
	}

}
