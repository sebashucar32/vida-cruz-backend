package com.vidacruz.asistente.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/** Circuit breaker del proveedor de IA. Su estado se publica en las métricas resilience4j.*. */
@Configuration
public class CircuitBreakerConfiguration {

    @Bean
    public CircuitBreaker llmCircuitBreaker(
            MeterRegistry meterRegistry,
            @Value("${app.llm.circuit-breaker.ventana-llamadas:10}") int ventana,
            @Value("${app.llm.circuit-breaker.minimo-llamadas:4}") int minimo,
            @Value("${app.llm.circuit-breaker.porcentaje-fallos:50}") float porcentajeFallos,
            @Value("${app.llm.circuit-breaker.espera-abierto:30s}") Duration esperaAbierto) {

        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(ventana)
                .minimumNumberOfCalls(minimo)
                .failureRateThreshold(porcentajeFallos)
                .waitDurationInOpenState(esperaAbierto)
                .permittedNumberOfCallsInHalfOpenState(2)
                .build());
        CircuitBreaker circuitBreaker = registry.circuitBreaker("llm");
        TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(registry).bindTo(meterRegistry);
        return circuitBreaker;
    }
}
