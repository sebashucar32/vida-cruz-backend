package com.vidacruz.triage.domain.port.out;

import reactor.core.publisher.Mono;

/**
 * Puerto de salida: ejecuta una operación de forma atómica.
 *
 * Garantiza que el cambio del paciente y su auditoría (RN-04) se guarden
 * juntos o no se guarde ninguno. Los eventos Kafka se publican fuera, una vez
 * confirmada la transacción.
 */
public interface TransaccionPort {

    <T> Mono<T> ejecutar(Mono<T> operacion);
}
