package com.vidacruz.asistente.infrastructure.adapters.out.ia;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Embeddings deterministas y sin red: cada palabra suma en una posición del vector.
 * Aproxima la similitud por vocabulario común; no mide la calidad de los embeddings reales.
 */
public class EmbeddingModelDePrueba implements EmbeddingModel {

    private static final int DIMENSIONES = 4096;
    private static final Set<String> VACIAS = Set.of("ante", "como", "con", "cual", "cuales", "cuando", "del",
            "las", "los", "para", "por", "que", "son", "una");

    @Override
    public float[] embed(String texto) {
        float[] vector = new float[DIMENSIONES];
        String normalizado = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        for (String palabra : normalizado.split("[^a-z]+")) {
            if (palabra.length() > 2 && !VACIAS.contains(palabra)) {
                vector[Math.floorMod(palabra.hashCode(), DIMENSIONES)] = 1;
            }
        }
        return vector;
    }

    @Override
    public float[] embed(Document documento) {
        return embed(documento.getText());
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> resultados = new ArrayList<>();
        for (String texto : request.getInstructions()) {
            resultados.add(new Embedding(embed(texto), resultados.size()));
        }
        return new EmbeddingResponse(resultados);
    }

    @Override
    public int dimensions() {
        return DIMENSIONES;
    }
}
