package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import com.vidacruz.triage.domain.model.ReporteOperacion;
import com.vidacruz.triage.domain.port.out.ReporteOperacionRepositoryPort;
import io.r2dbc.spi.Row;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ReporteOperacionPersistenceAdapter implements ReporteOperacionRepositoryPort {
    private final DatabaseClient databaseClient;
    private final String sql;

    public ReporteOperacionPersistenceAdapter(
            DatabaseClient databaseClient,
            @Value("classpath:sql/reporte-operacion.sql") Resource sqlResource) throws IOException {
        this.databaseClient = databaseClient;
        this.sql = sqlResource.getContentAsString(StandardCharsets.UTF_8);
    }

    @Override
    public Flux<ReporteOperacion> obtenerReporte(Instant desde, Instant hasta) {
        return databaseClient.sql(sql)
                .bind("desde", desde)
                .bind("hasta", hasta)
                .map((row, rowMetadata) -> mapear(row))
                .all();
    }

    private ReporteOperacion mapear(Row row) {
        Object hora = row.get("hora");
        Instant horaInstant = hora instanceof OffsetDateTime offset
                ? offset.toInstant()
                : Instant.parse(hora.toString());

        Map<String, Long> conteoPorNivel = new LinkedHashMap<>();
        conteoPorNivel.put("CRITICO", obtenerLong(row, "critico"));
        conteoPorNivel.put("URGENTE", obtenerLong(row, "urgente"));
        conteoPorNivel.put("URGENTE_2", obtenerLong(row, "urgente_2"));
        conteoPorNivel.put("NO_URGENTE", obtenerLong(row, "no_urgente"));
        conteoPorNivel.put("NO_URGENTE_2", obtenerLong(row, "no_urgente_2"));

        return new ReporteOperacion(
                horaInstant,
                obtenerLong(row, "total_pacientes"),
                conteoPorNivel,
                obtenerDouble(row, "promedio_espera_minutos"),
                obtenerDouble(row, "p95_espera_minutos")
        );
    }

    private Long obtenerLong(Row row, String columna) {
        Number valor = row.get(columna, Number.class);
        return valor == null ? 0L : valor.longValue();
    }

    private Double obtenerDouble(Row row, String columna) {
        Number valor = row.get(columna, Number.class);
        return valor == null ? 0.0 : valor.doubleValue();
    }
}
