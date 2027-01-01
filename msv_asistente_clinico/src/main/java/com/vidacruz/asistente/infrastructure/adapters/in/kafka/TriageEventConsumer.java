package com.vidacruz.asistente.infrastructure.adapters.in.kafka;

import com.vidacruz.asistente.domain.port.in.ProcesarEventoTriagePort;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.kafka.receiver.KafkaReceiver;

@Component
public class TriageEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TriageEventConsumer.class);

    private final KafkaReceiver<String, String> kafkaReceiver;
    private final ProcesarEventoTriagePort procesarEventoTriagePort;

    public TriageEventConsumer(KafkaReceiver<String, String> kafkaReceiver,
                               ProcesarEventoTriagePort procesarEventoTriagePort) {
        this.kafkaReceiver = kafkaReceiver;
        this.procesarEventoTriagePort = procesarEventoTriagePort;
    }

    @PostConstruct
    public void iniciarConsumo() {
        kafkaReceiver.receive()
                .concatMap(record -> procesarEventoTriagePort.procesar(record.value())
                        .doOnSuccess(ignored -> record.receiverOffset().acknowledge())
                        .doOnSuccess(ignored -> log.debug(
                                "Evento de triaje procesado: {}", record.value()))
                        .onErrorResume(error -> {
                            log.error("Evento de triaje inválido, no se confirmará el offset: {}",
                                    error.getMessage());
                            return reactor.core.publisher.Mono.empty();
                        }))
                .subscribe();
    }
}
