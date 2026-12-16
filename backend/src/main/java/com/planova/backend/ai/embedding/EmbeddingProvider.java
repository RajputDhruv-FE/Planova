package com.planova.backend.ai.embedding;

public interface EmbeddingProvider {
    float[] embedDocument(String text);
    float[] embedQuery(String text);
}
