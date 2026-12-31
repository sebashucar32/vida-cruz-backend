package com.vidacruz.triage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Punto de entrada del microservicio msv-triage.
 *
 * @EnableScheduling activa el scheduler de Spring necesario para
 * el monitoreo periódico de SLA (SlaMonitorScheduler).
 */
@SpringBootApplication
@EnableScheduling
public class MsvTriageApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsvTriageApplication.class, args);
    }
}
