package com.planova.backend.ai.embedding;

import com.google.genai.Client;
import com.google.genai.errors.ApiException;
import com.google.genai.types.EmbedContentConfig;
import java.util.List;
import java.util.Set;

public final class GeminiEmbeddingProvider implements EmbeddingProvider {
    private final Client client;
    private final String model;
    private final int dimensions;
    private final long backoffMillis;

    public GeminiEmbeddingProvider(Client client, String model, int dimensions, long backoffMillis) {
        if (dimensions != 768 || !"gemini-embedding-001".equals(model) || backoffMillis < 0)
            throw new IllegalArgumentException("Unsupported embedding configuration");
        this.client = java.util.Objects.requireNonNull(client);
        this.model = model;
        this.dimensions = dimensions;
        this.backoffMillis = backoffMillis;
    }
    @Override public float[] embedDocument(String text) { return embed(text, "RETRIEVAL_DOCUMENT"); }
    @Override public float[] embedQuery(String text) { return embed(text, "RETRIEVAL_QUERY"); }
    private float[] embed(String text, String task) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Blank input");
        var config = EmbedContentConfig.builder().taskType(task).outputDimensionality(dimensions).build();
        for (int attempt = 1; ; attempt++) {
            try {
                var result = client.models.embedContent(model, List.of(text), config);
                var embeddings = result.embeddings().orElseThrow(() -> new IllegalStateException("Missing embeddings"));
                if (embeddings.size() != 1) throw new IllegalStateException("Wrong embedding count");
                return validate(embeddings.getFirst().values().orElseThrow(() -> new IllegalStateException("Missing values")), dimensions);
            } catch (ApiException e) {
                if (attempt >= 3 || !Set.of(500,502,503,504).contains(e.code())) throw e;
                try { Thread.sleep(backoffMillis * attempt); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Embedding retry interrupted", interrupted);
                }
            }
        }
    }
    public static float[] validate(List<Float> values, int dimensions) {
        if (values == null || values.size() != dimensions) throw new IllegalStateException("Wrong dimensions");
        float[] vector = new float[dimensions]; double norm = 0;
        for (int i=0;i<dimensions;i++) {
            Float v = values.get(i);
            if (v == null || !Float.isFinite(v)) throw new IllegalStateException("Invalid component");
            vector[i] = v; norm += (double)v*v;
        }
        if (!(norm > 0) || !Double.isFinite(norm)) throw new IllegalStateException("Invalid norm");
        return vector;
    }
}
