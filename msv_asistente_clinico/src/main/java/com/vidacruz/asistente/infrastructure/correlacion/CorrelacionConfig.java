package com.vidacruz.asistente.infrastructure.correlacion;

import io.micrometer.context.ContextRegistry;
import org.slf4j.MDC;
import org.springframework.context.annotation.Configuration;

/**
 * Copia el correlationId del contexto de Reactor al MDC.
 *
 * En código reactivo una petición salta de hilo, así que el MDC por sí solo se pierde.
 * Con spring.reactor.context-propagation=auto, Reactor lo restaura en cada hilo.
 */
@Configuration
public class CorrelacionConfig {

    public CorrelacionConfig() {
        ContextRegistry.getInstance().registerThreadLocalAccessor(
                Correlacion.CLAVE,
                () -> MDC.get(Correlacion.CLAVE),
                valor -> MDC.put(Correlacion.CLAVE, valor),
                () -> MDC.remove(Correlacion.CLAVE));
    }
}
