package com.vidacruz.asistente.infrastructure.config;

import io.r2dbc.spi.ConnectionFactory;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.r2dbc.config.EnableR2dbcAuditing;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;

/**
 * Configuración de R2DBC (acceso reactivo a PostgreSQL) para msv-asistente-clinico.
 *
 * Spring Boot auto-configura la ConnectionFactory leyendo spring.r2dbc.*
 * definidos en application.yml, por lo que aquí solo se habilitan las
 * anotaciones y se gestiona Flyway de forma programática.
 *
 * Flyway necesita una URL JDBC (bloqueante) para ejecutar las migraciones
 * antes de que R2DBC empiece a usarlas.
 */
@Configuration
@EnableR2dbcRepositories(basePackages = "com.vidacruz.asistente.infrastructure.adapters.out.persistence")
@EnableR2dbcAuditing
public class R2dbcConfig {

    @Value("${spring.flyway.url}")
    private String flywayUrl;

    @Value("${spring.flyway.user}")
    private String flywayUser;

    @Value("${spring.flyway.password}")
    private String flywayPassword;

    /**
     * Ejecuta las migraciones Flyway al arrancar.
     * Las migraciones SQL van en: src/main/resources/db/migration/
     */
    @Bean(initMethod = "migrate")
    public Flyway flyway() {
        return Flyway.configure()
                .dataSource(flywayUrl, flywayUser, flywayPassword)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();
    }
}
