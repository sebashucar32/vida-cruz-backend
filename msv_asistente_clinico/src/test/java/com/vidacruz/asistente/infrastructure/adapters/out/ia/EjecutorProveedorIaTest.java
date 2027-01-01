package com.vidacruz.asistente.infrastructure.adapters.out.ia;

import com.vidacruz.asistente.domain.model.AsistenteNoDisponibleException;
import com.vidacruz.asistente.infrastructure.config.CircuitBreakerConfiguration;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EjecutorProveedorIaTest {

    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private final CircuitBreaker circuitBreaker = new CircuitBreakerConfiguration()
            .llmCircuitBreaker(metricas, 4, 4, 50, Duration.ofMinutes(1));

    @Test
    void abreElCircuitoYDejaDeLlamarAlProveedor() {
        AtomicInteger llamadas = new AtomicInteger();
        Callable<String> proveedorCaido = () -> {
            llamadas.incrementAndGet();
            throw new IllegalStateException("429 cuota agotada");
        };
        EjecutorProveedorIa ejecutor = ejecutor(Duration.ofSeconds(5));

        for (int i = 0; i < 10; i++) {
            StepVerifier.create(ejecutor.ejecutar("chat", proveedorCaido))
                    .verifyError(AsistenteNoDisponibleException.class);
        }

        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.getState());
        assertEquals(4, llamadas.get());
        assertEquals(4, metricas.get("asistente.llm.latencia")
                .tags("operacion", "chat", "resultado", "error").timer().count());
    }

    @Test
    void unaRespuestaLentaCuentaComoFallo() {
        StepVerifier.create(ejecutor(Duration.ofMillis(50)).ejecutar("chat", () -> {
            Thread.sleep(5_000);
            return "tarde";
        })).verifyError(AsistenteNoDisponibleException.class);

        assertEquals(1, circuitBreaker.getMetrics().getNumberOfFailedCalls());
    }

    @Test
    void laLlamadaBloqueanteNoCorreEnUnHiloReactivo() {
        AtomicBoolean hiloNoBloqueante = new AtomicBoolean(true);

        StepVerifier.create(ejecutor(Duration.ofSeconds(5)).ejecutar("chat", () -> {
            hiloNoBloqueante.set(Schedulers.isInNonBlockingThread());
            return "ok";
        }).subscribeOn(Schedulers.parallel())).expectNext("ok").verifyComplete();

        assertFalse(hiloNoBloqueante.get());
    }

    private EjecutorProveedorIa ejecutor(Duration timeout) {
        return new EjecutorProveedorIa(circuitBreaker, metricas, timeout);
    }
}
