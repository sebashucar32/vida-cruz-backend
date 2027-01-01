package com.vidacruz.asistente.infrastructure.adapters.out.ia;

import com.vidacruz.asistente.domain.model.AsistenteNoDisponibleException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.concurrent.Callable;

/**
 * Única puerta de salida hacia el proveedor de IA (embeddings y chat).
 *
 *  - El cliente de Spring AI es bloqueante: se ejecuta en boundedElastic, nunca en el event loop.
 *  - Timeout y circuit breaker: tras varios fallos se deja de llamar al proveedor un tiempo.
 *  - Cualquier fallo sale como AsistenteNoDisponibleException (503, modo degradado).
 *  - Publica la latencia en la métrica "asistente.llm.latencia".
 */
@Component
public class EjecutorProveedorIa {

    private static final Logger log = LoggerFactory.getLogger(EjecutorProveedorIa.class);

    private final CircuitBreaker circuitBreaker;
    private final MeterRegistry meterRegistry;
    private final Duration timeout;

    public EjecutorProveedorIa(CircuitBreaker llmCircuitBreaker,
                               MeterRegistry meterRegistry,
                               @Value("${app.llm.timeout:20s}") Duration timeout) {
        this.circuitBreaker = llmCircuitBreaker;
        this.meterRegistry = meterRegistry;
        this.timeout = timeout;
    }

    public <T> Mono<T> ejecutar(String operacion, Callable<T> llamada) {
        return Mono.fromCallable(llamada)
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(timeout)
                .transformDeferred(original -> medir(operacion, original))
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .onErrorMap(error -> {
                    log.warn("Proveedor de IA no disponible [operacion={}, circuito={}]: {}",
                            operacion, circuitBreaker.getState(), error.toString());
                    return new AsistenteNoDisponibleException(error);
                });
    }

    /** Va por dentro del circuit breaker: solo mide llamadas que de verdad salieron. */
    private <T> Mono<T> medir(String operacion, Mono<T> original) {
        Timer.Sample inicio = Timer.start(meterRegistry);
        return original.doFinally(senal -> inicio.stop(Timer.builder("asistente.llm.latencia")
                .description("Latencia de las llamadas al proveedor de IA")
                .tag("operacion", operacion)
                .tag("resultado", senal == SignalType.ON_COMPLETE ? "exito" : "error")
                .register(meterRegistry)));
    }
}
