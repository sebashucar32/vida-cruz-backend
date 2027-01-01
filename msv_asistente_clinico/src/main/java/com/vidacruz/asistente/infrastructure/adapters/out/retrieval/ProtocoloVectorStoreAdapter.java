package com.vidacruz.asistente.infrastructure.adapters.out.retrieval;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidacruz.asistente.domain.model.ProtocoloSeccion;
import com.vidacruz.asistente.domain.port.out.BuscarProtocolosPort;
import com.vidacruz.asistente.infrastructure.adapters.out.ia.EjecutorProveedorIa;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Búsqueda semántica sobre el corpus con un vector store en memoria (ver docs/adr/ADR-002).
 *
 * El índice se construye en la primera consulta y no al arrancar: así el servicio
 * levanta, y /estado-urgencias funciona, aunque el proveedor de IA esté caído.
 */
@Component
public class ProtocoloVectorStoreAdapter implements BuscarProtocolosPort {

    private static final String CORPUS_PATH = "corpus/protocolos-clinicos.json";

    private final Map<String, ProtocoloSeccion> seccionesPorId = new LinkedHashMap<>();
    private final EmbeddingModel embeddingModel;
    private final EjecutorProveedorIa ejecutor;
    private final int maxResultados;
    private final double similitudMinima;
    private volatile VectorStore indice;

    public ProtocoloVectorStoreAdapter(ObjectMapper objectMapper,
                                       EmbeddingModel embeddingModel,
                                       EjecutorProveedorIa ejecutor,
                                       @Value("${app.rag.max-resultados:4}") int maxResultados,
                                       @Value("${app.rag.similitud-minima:0.55}") double similitudMinima) {
        this.embeddingModel = embeddingModel;
        this.ejecutor = ejecutor;
        this.maxResultados = maxResultados;
        this.similitudMinima = similitudMinima;
        cargarCorpus(objectMapper).forEach(seccion ->
                seccionesPorId.put(seccion.protocolo() + "/" + seccion.seccion(), seccion));
    }

    @Override
    public Flux<ProtocoloSeccion> buscarPorPregunta(String pregunta) {
        return ejecutor.ejecutar("embeddings", () -> buscar(pregunta))
                .flatMapIterable(secciones -> secciones);
    }

    private List<ProtocoloSeccion> buscar(String pregunta) {
        return obtenerIndice()
                .similaritySearch(SearchRequest.builder()
                        .query(pregunta)
                        .topK(maxResultados)
                        .similarityThreshold(similitudMinima)
                        .build())
                .stream()
                .map(documento -> seccionesPorId.get(documento.getId()))
                .toList();
    }

    /** Solo se publica un índice completo: si falla a medias, la siguiente consulta lo reintenta. */
    private VectorStore obtenerIndice() {
        if (indice == null) {
            synchronized (this) {
                if (indice == null) {
                    VectorStore nuevo = SimpleVectorStore.builder(embeddingModel).build();
                    nuevo.add(seccionesPorId.entrySet().stream()
                            .map(entrada -> new Document(entrada.getKey(), textoIndexable(entrada.getValue()), Map.of()))
                            .toList());
                    indice = nuevo;
                }
            }
        }
        return indice;
    }

    private String textoIndexable(ProtocoloSeccion seccion) {
        return "%s. %s: %s (%s)".formatted(seccion.titulo(), seccion.seccion(), seccion.contenido(),
                String.join(", ", seccion.palabrasClave()));
    }

    private List<ProtocoloSeccion> cargarCorpus(ObjectMapper objectMapper) {
        try (var input = new ClassPathResource(CORPUS_PATH).getInputStream()) {
            return Arrays.asList(objectMapper.readValue(input, ProtocoloSeccion[].class));
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo cargar el corpus de protocolos clínicos", exception);
        }
    }
}
