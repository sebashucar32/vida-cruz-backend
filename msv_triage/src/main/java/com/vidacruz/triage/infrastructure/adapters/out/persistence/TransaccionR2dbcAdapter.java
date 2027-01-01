package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import com.vidacruz.triage.domain.port.out.TransaccionPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

/** Adaptador de salida: transacciones reactivas de Spring sobre R2DBC. */
@Component
public class TransaccionR2dbcAdapter implements TransaccionPort {

    private final TransactionalOperator transactionalOperator;

    public TransaccionR2dbcAdapter(TransactionalOperator transactionalOperator) {
        this.transactionalOperator = transactionalOperator;
    }

    @Override
    public <T> Mono<T> ejecutar(Mono<T> operacion) {
        return transactionalOperator.transactional(operacion);
    }
}
