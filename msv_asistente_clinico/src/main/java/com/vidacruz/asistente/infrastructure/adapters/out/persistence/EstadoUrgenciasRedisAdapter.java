package com.vidacruz.asistente.infrastructure.adapters.out.persistence;

import com.vidacruz.asistente.domain.model.EstadoUrgencias;
import com.vidacruz.asistente.domain.port.out.EstadoUrgenciasRepositoryPort;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class EstadoUrgenciasRedisAdapter implements EstadoUrgenciasRepositoryPort {

    private static final String PACIENTES_ACTIVOS_KEY = "vida-cruz:estado-urgencias:pacientes-activos";
    private static final List<String> NIVELES = List.of(
            "CRITICO", "URGENTE", "URGENTE_2", "NO_URGENTE", "NO_URGENTE_2");
    private static final Set<String> NIVELES_VALIDOS = Set.of(
            "CRITICO", "URGENTE", "URGENTE_2", "NO_URGENTE", "NO_URGENTE_2");

    private final ReactiveStringRedisTemplate redisTemplate;

    public EstadoUrgenciasRedisAdapter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> actualizarPaciente(String pacienteId, String nivelTriage, String estado) {
        if ("ALTA".equalsIgnoreCase(estado == null ? "" : estado.trim())) {
            return redisTemplate.<String, String>opsForHash()
                    .remove(PACIENTES_ACTIVOS_KEY, pacienteId)
                    .then();
        }

        if (nivelTriage == null) {
            return Mono.empty();
        }

        String nivel = nivelTriage.trim().toUpperCase();
        if (!NIVELES_VALIDOS.contains(nivel)) {
            return Mono.error(new IllegalArgumentException("Nivel de triaje no válido: " + nivelTriage));
        }

        return redisTemplate.<String, String>opsForHash()
                .put(PACIENTES_ACTIVOS_KEY, pacienteId, nivel)
                .then();
    }

    @Override
    public Mono<EstadoUrgencias> obtener() {
        Map<String, Long> conteos = new LinkedHashMap<>();
        NIVELES.forEach(nivel -> conteos.put(nivel, 0L));

        return redisTemplate.<String, String>opsForHash()
                .values(PACIENTES_ACTIVOS_KEY)
                .collectList()
                .map(niveles -> {
                    for (String nivel : niveles) {
                        if (NIVELES_VALIDOS.contains(nivel)) {
                            conteos.put(nivel, conteos.get(nivel) + 1);
                        }
                    }
                    return new EstadoUrgencias(conteos);
                });
    }
}
