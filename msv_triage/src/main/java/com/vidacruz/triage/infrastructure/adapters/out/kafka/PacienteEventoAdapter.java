package com.vidacruz.triage.infrastructure.adapters.out.kafka;

import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderRecord;

/**
 * Adaptador de salida: publica eventos de paciente en Kafka.
 *
 * Usa el KafkaSender reactivo configurado en KafkaConfig.
 * El payload JSON se construye directamente para evitar dependencias extra;
 * Jackson ya está disponible transitivamente con WebFlux si se necesitase.
 *
 * Eventos publicados:
 *  - paciente_registrado   → al completar el POST de registro
 *  - paciente_en_consulta  → al hacer PATCH con estado EN_CONSULTA
 *  - paciente_alta         → al hacer PATCH con estado ALTA
 *  - paciente_escalado     → cuando el scheduler detecta SLA vencido (RN-02)
 */
@Component
public class PacienteEventoAdapter implements PacienteEventoPort {

    private static final Logger log = LoggerFactory.getLogger(PacienteEventoAdapter.class);

    private final KafkaSender<String, String> kafkaSender;
    private final String topic;

    public PacienteEventoAdapter(
            KafkaSender<String, String> kafkaSender,
            @Value("${app.kafka.topics.triage-eventos}") String topic) {
        this.kafkaSender = kafkaSender;
        this.topic = topic;
    }

    @Override
    public Mono<Void> publicarPacienteRegistrado(Paciente paciente) {
        return publicar("paciente_registrado", paciente);
    }

    @Override
    public Mono<Void> publicarPacienteEnConsulta(Paciente paciente) {
        return publicar("paciente_en_consulta", paciente);
    }

    @Override
    public Mono<Void> publicarPacienteAlta(Paciente paciente) {
        return publicar("paciente_alta", paciente);
    }

    @Override
    public Mono<Void> publicarPacienteEscalado(Paciente paciente) {
        return publicar("paciente_escalado", paciente);
    }

    // ----------------------------------------------------------------
    // Interno
    // ----------------------------------------------------------------

    private Mono<Void> publicar(String tipoEvento, Paciente paciente) {
        String payload = buildPayload(tipoEvento, paciente);
        String key = paciente.getId().toString();

        ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, payload);
        SenderRecord<String, String, String> senderRecord = SenderRecord.create(record, key);

        return kafkaSender.send(Mono.just(senderRecord))
                .doOnNext(result -> log.info(
                        "Evento publicado [topic={}, evento={}, pacienteId={}]",
                        topic, tipoEvento, key))
                .doOnError(err -> log.error(
                        "Error publicando evento Kafka [evento={}, pacienteId={}]: {}",
                        tipoEvento, key, err.getMessage()))
                .then();
    }

    private String buildPayload(String tipoEvento, Paciente p) {
        return String.format("""
                {
                  "evento": "%s",
                  "id": "%s",
                  "nivelTriage": "%s",
                  "slaMinutos": %d,
                  "estado": "%s",
                  "escalado": %b,
                  "fechaRegistro": "%s"
                }""",
                tipoEvento,
                p.getId(),
                p.getNivelTriage().name(),
                p.getNivelTriage().getSlaMinutos(),
                p.getEstado(),
                p.isEscalado(),
                p.getFechaRegistro().toString()
        );
    }
}
