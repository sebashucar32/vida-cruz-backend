package com.vidacruz.triage.infrastructure.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderOptions;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuración de Kafka reactivo para msv-triage.
 *
 * - KafkaSender: publica eventos hacia otros microservicios (ej. notificar al asistente clínico).
 *
 * Nota: KafkaReceiver se instanciará de forma lazy dentro del listener
 * cuando se implemente el consumo de comandos desde msv-asistente-clinico,
 * para evitar que el contexto Spring falle al arrancar si Kafka no está disponible.
 *
 * Los topics y bootstrap-servers se configuran en application.yml.
 */
@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    // ----------------------------------------------------------------
    // Productor reactivo
    // ----------------------------------------------------------------

    @Bean
    public SenderOptions<String, String> senderOptions() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        // Garantía de entrega: todos los ISR deben confirmar
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.RETRIES_CONFIG, 3);
        return SenderOptions.create(props);
    }

    @Bean
    public KafkaSender<String, String> kafkaSender(SenderOptions<String, String> senderOptions) {
        return KafkaSender.create(senderOptions);
    }
}
