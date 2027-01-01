package com.vidacruz.triage.infrastructure.adapters.out.kafka;

import com.vidacruz.triage.infrastructure.correlacion.Correlacion;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderRecord;
import reactor.kafka.sender.SenderResult;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class PublicadorKafkaTest {

    private final KafkaSender<String, String> kafkaSender = mock(KafkaSender.class);
    private final SenderResult<String> resultado = mock(SenderResult.class);
    private final List<SenderRecord<String, String, String>> enviados = new ArrayList<>();

    PublicadorKafkaTest() {
        when(kafkaSender.<String>send(any())).thenAnswer(invocacion -> Flux
                .from((Publisher<SenderRecord<String, String, String>>) invocacion.getArgument(0))
                .doOnNext(enviados::add)
                .map(enviado -> resultado));
    }

    @Test
    void agregaElCorrelationIdComoCabecera() {
        StepVerifier.create(new PublicadorKafka(kafkaSender).enviar("topic", "k", "{}")
                        .contextWrite(Context.of(Correlacion.CLAVE, "abc-123")))
                .verifyComplete();

        assertThat(enviados.get(0).headers().lastHeader("X-Correlation-Id").value())
                .asString().isEqualTo("abc-123");
    }

    @Test
    void propagaElErrorInformadoPorKafka() {
        when(resultado.exception()).thenReturn(new IllegalStateException("broker caído"));

        StepVerifier.create(new PublicadorKafka(kafkaSender).enviar("topic", "k", "{}"))
                .verifyErrorMessage("broker caído");
    }
}
