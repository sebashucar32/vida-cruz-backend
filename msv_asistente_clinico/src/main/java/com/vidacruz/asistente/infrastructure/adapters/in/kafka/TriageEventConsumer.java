package com.vidacruz.asistente.infrastructure.adapters.in.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.vidacruz.asistente.domain.port.in.ProcesarEventoTriagePort;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverRecord;
import reactor.util.retry.Retry;
import reactor.util.retry.RetryBackoffSpec;

import java.time.Duration;

/**
 * Consume triaje.eventos en orden y confirma el offset solo cuando el evento terminó.
 *
 *  - Evento inválido (JSON o datos incorrectos): se registra y se confirma; reintentarlo
 *    nunca funcionaría y bloquearía la partición.
 *  - Fallo de infraestructura (p. ej. Redis caído): se reintenta con espera exponencial
 *    sin avanzar, para no perder eventos.
 */
@Component
public class TriageEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TriageEventConsumer.class);
    private static final Duration ESPERA_INICIAL = Duration.ofSeconds(1);
    private static final Duration ESPERA_MAXIMA = Duration.ofSeconds(30);

    private final KafkaReceiver<String, String> kafkaReceiver;
    private final ProcesarEventoTriagePort procesarEventoTriagePort;
    private Disposable suscripcion;

    public TriageEventConsumer(KafkaReceiver<String, String> kafkaReceiver,
                               ProcesarEventoTriagePort procesarEventoTriagePort) {
        this.kafkaReceiver = kafkaReceiver;
        this.procesarEventoTriagePort = procesarEventoTriagePort;
    }

    @PostConstruct
    public void iniciarConsumo() {
        suscripcion = consumir().subscribe();
    }

    @PreDestroy
    public void detenerConsumo() {
        if (suscripcion != null) {
            suscripcion.dispose();
        }
    }

    Flux<Void> consumir() {
        return Flux.defer(kafkaReceiver::receive)
                .concatMap(this::procesarRegistro)
                .retryWhen(reintentar("consumo de Kafka"));
    }

    private Mono<Void> procesarRegistro(ReceiverRecord<String, String> registro) {
        return Mono.defer(() -> procesarEventoTriagePort.procesar(registro.value()))
                .retryWhen(reintentar("evento de triaje").filter(error -> !esEventoInvalido(error)))
                .onErrorResume(this::esEventoInvalido, error -> {
                    log.error("Evento de triaje inválido, se descarta [particion={}, offset={}]: {}",
                            registro.partition(), registro.offset(), error.getMessage());
                    return Mono.empty();
                })
                .then(Mono.fromRunnable(() -> registro.receiverOffset().acknowledge()));
    }

    private boolean esEventoInvalido(Throwable error) {
        return error instanceof IllegalArgumentException || error instanceof JsonProcessingException;
    }

    private RetryBackoffSpec reintentar(String operacion) {
        return Retry.backoff(Long.MAX_VALUE, ESPERA_INICIAL)
                .maxBackoff(ESPERA_MAXIMA)
                .doBeforeRetry(senal -> log.warn("Reintentando {} (intento {}): {}",
                        operacion, senal.totalRetries() + 1, String.valueOf(senal.failure())));
    }
}
