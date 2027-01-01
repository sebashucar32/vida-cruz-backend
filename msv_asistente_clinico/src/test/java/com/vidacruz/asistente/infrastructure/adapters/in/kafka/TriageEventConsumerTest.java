package com.vidacruz.asistente.infrastructure.adapters.in.kafka;

import com.vidacruz.asistente.domain.port.in.ProcesarEventoTriagePort;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOffset;
import reactor.kafka.receiver.ReceiverRecord;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TriageEventConsumerTest {

    private final ReceiverOffset offset1 = mock(ReceiverOffset.class);
    private final ReceiverOffset offset2 = mock(ReceiverOffset.class);

    @Test
    void reintentaSinAvanzarCuandoFallaLaInfraestructura() {
        AtomicInteger intentos = new AtomicInteger();
        List<String> procesados = new ArrayList<>();
        TriageEventConsumer consumer = consumidor(evento -> Mono.defer(() -> {
            if (evento.equals("e1") && intentos.incrementAndGet() < 3) {
                return Mono.error(new IllegalStateException("Redis no disponible"));
            }
            procesados.add(evento);
            return Mono.empty();
        }));

        StepVerifier.withVirtualTime(consumer::consumir)
                .thenAwait(Duration.ofMinutes(2))
                .verifyComplete();

        assertEquals(List.of("e1", "e2"), procesados);
        verify(offset1).acknowledge();
        verify(offset2).acknowledge();
    }

    @Test
    void descartaElEventoInvalidoYContinua() {
        List<String> procesados = new ArrayList<>();
        TriageEventConsumer consumer = consumidor(evento -> {
            if (evento.equals("e1")) {
                return Mono.error(new IllegalArgumentException("sin id"));
            }
            procesados.add(evento);
            return Mono.empty();
        });

        StepVerifier.create(consumer.consumir()).verifyComplete();

        assertEquals(List.of("e2"), procesados);
        verify(offset1).acknowledge();
    }

    @Test
    void continuaLaCorrelacionIniciadaEnTriage() {
        List<String> correlaciones = new ArrayList<>();
        TriageEventConsumer consumer = consumidor(evento -> Mono.deferContextual(contexto -> {
            correlaciones.add(contexto.get("correlationId"));
            return Mono.empty();
        }));

        StepVerifier.create(consumer.consumir()).verifyComplete();

        assertEquals("corr-e1", correlaciones.get(0));
    }

    @SuppressWarnings("unchecked")
    private TriageEventConsumer consumidor(ProcesarEventoTriagePort port) {
        KafkaReceiver<String, String> receiver = mock(KafkaReceiver.class);
        when(receiver.receive()).thenReturn(Flux.just(registro("e1", offset1), registro("e2", offset2)));
        return new TriageEventConsumer(receiver, port);
    }

    private ReceiverRecord<String, String> registro(String valor, ReceiverOffset offset) {
        ConsumerRecord<String, String> registro = new ConsumerRecord<>("triaje.eventos", 0, 0, "k", valor);
        registro.headers().add("X-Correlation-Id", ("corr-" + valor).getBytes());
        return new ReceiverRecord<>(registro, offset);
    }
}
