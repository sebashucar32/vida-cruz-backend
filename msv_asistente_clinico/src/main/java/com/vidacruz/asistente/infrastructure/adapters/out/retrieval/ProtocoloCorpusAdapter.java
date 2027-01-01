package com.vidacruz.asistente.infrastructure.adapters.out.retrieval;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidacruz.asistente.domain.model.ProtocoloSeccion;
import com.vidacruz.asistente.domain.port.out.BuscarProtocolosPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ProtocoloCorpusAdapter implements BuscarProtocolosPort {

    private static final String CORPUS_PATH = "corpus/protocolos-clinicos.json";
    private static final double MINIMUM_RELEVANCE = 0.60;
    private static final int MAX_RESULTS = 3;
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "al", "ante", "como", "con", "cual", "cuales", "cuando",
            "de", "del", "el", "en", "es", "la", "las", "lo", "los",
            "para", "por", "que", "se", "si", "sin", "son", "un", "una",
            "y"
    );

    private final List<ProtocoloSeccion> secciones;

    public ProtocoloCorpusAdapter(ObjectMapper objectMapper) {
        try (var input = new ClassPathResource(CORPUS_PATH).getInputStream()) {
            this.secciones = List.copyOf(Arrays.asList(
                    objectMapper.readValue(input, ProtocoloSeccion[].class)));
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo cargar el corpus de protocolos clínicos", exception);
        }
    }

    @Override
    public Flux<ProtocoloSeccion> buscarPorPregunta(String pregunta) {
        Set<String> terminosPregunta = tokenizar(pregunta);
        if (terminosPregunta.isEmpty()) {
            return Flux.empty();
        }

        return Flux.fromIterable(secciones)
                .map(seccion -> new ResultadoBusqueda(seccion, calcularRelevancia(seccion, terminosPregunta)))
                .filter(resultado -> resultado.relevancia() >= MINIMUM_RELEVANCE)
                .sort(Comparator.comparingDouble(ResultadoBusqueda::relevancia)
                        .reversed()
                        .thenComparing(resultado -> resultado.seccion().protocolo())
                        .thenComparing(resultado -> resultado.seccion().seccion()))
                .take(MAX_RESULTS)
                .map(ResultadoBusqueda::seccion);
    }

    private double calcularRelevancia(ProtocoloSeccion seccion, Set<String> terminosPregunta) {
        String textoIndexado = seccion.protocolo() + " " + seccion.seccion() + " "
                + seccion.contenido() + " " + String.join(" ", seccion.palabrasClave());
        Set<String> terminosDocumento = tokenizar(textoIndexado);

        long coincidencias = terminosPregunta.stream()
                .filter(terminosDocumento::contains)
                .count();

        return (double) coincidencias / terminosPregunta.size();
    }

    private Set<String> tokenizar(String texto) {
        String normalizado = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);

        return Arrays.stream(normalizado.split("[^a-z0-9]+"))
                .filter(termino -> termino.length() > 2 && !STOP_WORDS.contains(termino))
                .collect(Collectors.toSet());
    }

    private record ResultadoBusqueda(ProtocoloSeccion seccion, double relevancia) {}
}
