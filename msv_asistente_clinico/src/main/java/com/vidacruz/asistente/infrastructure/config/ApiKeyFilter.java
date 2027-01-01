package com.vidacruz.asistente.infrastructure.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * Autenticación por API key en la cabecera X-API-Key (ver docs/adr/ADR-003).
 *
 * Todo exige la key salvo /actuator/health, que usan los probes de Docker y Kubernetes:
 * un endpoint nuevo queda protegido sin tener que acordarse de registrarlo.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)   // después de CorrelacionFilter
public class ApiKeyFilter implements WebFilter {

    public static final String CABECERA = "X-API-Key";
    private static final int LONGITUD_MINIMA = 16;
    private static final String SALUD = "/actuator/health";

    private final byte[] apiKey;
    private final byte[] cuerpoNoAutorizado;

    public ApiKeyFilter(@Value("${app.seguridad.api-key}") String apiKey, ObjectMapper objectMapper)
            throws JsonProcessingException {
        if (apiKey.trim().length() < LONGITUD_MINIMA) {
            throw new IllegalStateException(
                    "La variable de entorno API_KEY es obligatoria y debe tener al menos "
                            + LONGITUD_MINIMA + " caracteres");
        }
        this.apiKey = apiKey.trim().getBytes(StandardCharsets.UTF_8);
        this.cuerpoNoAutorizado = objectMapper.writeValueAsBytes(Map.of(
                "status", HttpStatus.UNAUTHORIZED.value(),
                "error", "API key ausente o inválida. Envíela en la cabecera " + CABECERA));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (esPublica(exchange.getRequest().getPath().value()) || tieneKeyValida(exchange)) {
            return chain.filter(exchange);
        }
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "ApiKey");   // obligatoria en un 401 (RFC 9110)
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return response.writeWith(Mono.fromSupplier(() -> response.bufferFactory().wrap(cuerpoNoAutorizado)));
    }

    private boolean esPublica(String ruta) {
        return ruta.equals(SALUD) || ruta.startsWith(SALUD + "/");
    }

    /** Comparación en tiempo constante, para no revelar la key midiendo cuánto tarda en fallar. */
    private boolean tieneKeyValida(ServerWebExchange exchange) {
        String recibida = exchange.getRequest().getHeaders().getFirst(CABECERA);
        return recibida != null && MessageDigest.isEqual(recibida.getBytes(StandardCharsets.UTF_8), apiKey);
    }
}
