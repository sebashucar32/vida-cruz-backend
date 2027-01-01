package com.vidacruz.asistente.infrastructure.correlacion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

/**
 * Asigna el correlationId de cada petición, lo devuelve en la respuesta y registra el acceso.
 * Es el primer filtro: también quedan correlacionados los rechazos 401.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelacionFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger(CorrelacionFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String id = Correlacion.validaONueva(exchange.getRequest().getHeaders().getFirst(Correlacion.CABECERA));
        exchange.getResponse().getHeaders().set(Correlacion.CABECERA, id);
        long inicio = System.nanoTime();

        return chain.filter(exchange)
                .doFinally(senal -> registrarAcceso(exchange, senal, inicio))
                .contextWrite(contexto -> contexto.put(Correlacion.CLAVE, id));
    }

    private void registrarAcceso(ServerWebExchange exchange, SignalType senal, long inicio) {
        String ruta = exchange.getRequest().getPath().value();
        if (ruta.startsWith("/actuator")) {
            return;   // los probes llenarían los logs
        }
        HttpStatusCode estado = exchange.getResponse().getStatusCode();
        int codigo = estado != null ? estado.value() : senal == SignalType.ON_ERROR ? 500 : 200;
        log.info("{} {} -> {} ({} ms)", exchange.getRequest().getMethod(), ruta, codigo,
                (System.nanoTime() - inicio) / 1_000_000);
    }
}
