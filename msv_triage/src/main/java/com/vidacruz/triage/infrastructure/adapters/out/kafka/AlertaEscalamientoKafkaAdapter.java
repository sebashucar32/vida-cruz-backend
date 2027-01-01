package com.vidacruz.triage.infrastructure.adapters.out.kafka;

import com.vidacruz.triage.domain.model.AlertaEscalamiento;
import com.vidacruz.triage.domain.port.out.AlertaEscalamientoPort;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderRecord;
import reactor.util.retry.Retry;

import java.time.Duration;

@Component
public class AlertaEscalamientoKafkaAdapter implements AlertaEscalamientoPort {

    private static final Logger log = LoggerFactory.getLogger(AlertaEscalamientoKafkaAdapter.class);

    private final KafkaSender<String, String> kafkaSender;
    private final String alertasTopic;
    private final String dlqTopic;

    public AlertaEscalamientoKafkaAdapter(
            KafkaSender<String, String> kafkaSender,
            @Value("${app.kafka.topics.alertas}") String alertasTopic,
            @Value("${app.kafka.topics.alertas-dlq}") String dlqTopic) {
        this.kafkaSender = kafkaSender;
        this.alertasTopic = alertasTopic;
        this.dlqTopic = dlqTopic;
    }

    @Override
    public Mono<Void> publicar(AlertaEscalamiento alerta) {
        String payload = buildPayload(alerta);
        String key = alerta.pacienteId().toString();

        return enviar(alertasTopic, key, payload)
                .retryWhen(Retry.backoff(3, Duration.ofMillis(250))
                        .filter(error -> error instanceof Exception)
                        .doBeforeRetry(signal -> log.warn(
                                "Reintentando alerta de escalamiento [paciente={}, intento={}]",
                                key, signal.totalRetries() + 1)))
                .onErrorResume(error -> enviar(dlqTopic, key, payload)
                        .doOnError(dlqError -> log.error(
                                "Alerta y DLQ fallaron [paciente={}, error={}]",
                                key, dlqError.getMessage()))
                        .onErrorResume(dlqError -> Mono.empty()))
                .then();
    }

    private Mono<Void> enviar(String topic, String key, String payload) {
        ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, payload);
        SenderRecord<String, String, String> senderRecord = SenderRecord.create(record, key);
        return kafkaSender.send(Mono.just(senderRecord))
                .doOnNext(result -> log.info(
                        "Alerta publicada [topic={}, paciente={}]", topic, key))
                .doOnError(error -> log.error(
                        "Fallo publicando alerta [topic={}, paciente={}, error={}]",
                        topic, key, error.getMessage()))
                .then();
    }

    private String buildPayload(AlertaEscalamiento alerta) {
        return String.format("""
                {
                  "tipo": "paciente_escalado",
                  "pacienteId": "%s",
                  "nivelTriage": "%s",
                  "slaMinutos": %d,
                  "estado": "%s",
                  "fechaRegistro": "%s",
                  "generadoEn": "%s",
                  "accionRequerida": "Atender al paciente escalado"
                }""",
                alerta.pacienteId(),
                alerta.nombreNivel(),
                alerta.slaMinutos(),
                alerta.estado(),
                alerta.fechaRegistro(),
                alerta.generadoEn()
        );
    }
}
