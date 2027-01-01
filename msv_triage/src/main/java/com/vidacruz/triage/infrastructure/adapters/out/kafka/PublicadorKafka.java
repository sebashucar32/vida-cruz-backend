package com.vidacruz.triage.infrastructure.adapters.out.kafka;

import com.vidacruz.triage.infrastructure.correlacion.Correlacion;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderRecord;

import java.nio.charset.StandardCharsets;

/** Envía un mensaje a Kafka con el correlationId de la operación en curso como cabecera. */
@Component
public class PublicadorKafka {

    private final KafkaSender<String, String> kafkaSender;

    public PublicadorKafka(KafkaSender<String, String> kafkaSender) {
        this.kafkaSender = kafkaSender;
    }

    public Mono<Void> enviar(String topic, String key, String payload) {
        return Mono.deferContextual(contexto -> {
            ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, payload);
            contexto.<String>getOrEmpty(Correlacion.CLAVE).ifPresent(id -> record.headers()
                    .add(Correlacion.CABECERA, id.getBytes(StandardCharsets.UTF_8)));

            return kafkaSender.send(Mono.just(SenderRecord.create(record, key)))
                    // El resultado trae el error de envío: sin esto un fallo podría pasar por éxito
                    .concatMap(resultado -> resultado.exception() == null
                            ? Mono.empty() : Mono.error(resultado.exception()))
                    .then();
        });
    }
}
