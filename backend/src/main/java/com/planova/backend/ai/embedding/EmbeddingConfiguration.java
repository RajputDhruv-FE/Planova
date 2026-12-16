package com.planova.backend.ai.embedding;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

@Configuration(proxyBeanMethods = false)
public class EmbeddingConfiguration {
    @Bean(destroyMethod = "close")
    @Lazy
    Client geminiEmbeddingClient(@Value("${planova.embedding.api-key}") String key,
                                 @Value("${planova.embedding.timeout-ms}") int timeout) {
        if (key.isBlank() || timeout <= 0) throw new IllegalStateException("Missing Gemini key or invalid timeout");
        return Client.builder().apiKey(key.trim()).vertexAI(false)
                .httpOptions(HttpOptions.builder().apiVersion("v1beta").timeout(timeout)
                        .retryOptions(HttpRetryOptions.builder().attempts(1).build()).build()).build();
    }
    @Bean
    @Lazy
    EmbeddingProvider embeddingProvider(Client geminiEmbeddingClient,
                                        @Value("${planova.embedding.model}") String model,
                                        @Value("${planova.embedding.dimensions}") int dimensions) {
        return new GeminiEmbeddingProvider(geminiEmbeddingClient, model, dimensions, 250);
    }
}
