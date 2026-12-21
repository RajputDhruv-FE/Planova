package com.planova.backend;

import com.planova.backend.ai.embedding.EmbeddingProvider;
import com.planova.backend.ai.embedding.GeminiEmbeddingProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named="RUN_GEMINI_TESTS", matches="true")
class GeminiEmbeddingIntegrationTest {
    @Autowired ApplicationContext context;
    @Autowired EmbeddingProvider provider;
    @Test void providerWiring() {
        assertInstanceOf(GeminiEmbeddingProvider.class, provider);
        assertEquals(1, context.getBeansOfType(EmbeddingProvider.class).size());
    }
    @Test void groqCoexistsWithoutSpringEmbeddingBean() {
        assertInstanceOf(OpenAiChatModel.class, context.getBean(ChatModel.class));
        assertEquals(1, context.getBeansOfType(ChatModel.class).size());
        assertTrue(context.getBeansOfType(EmbeddingModel.class).isEmpty());
    }
    @Test void liveDocumentAndQuery() {
        float[] doc = provider.embedDocument("JWT authentication and password hashing");
        float[] query = provider.embedQuery("How do users authenticate?");
        assertEquals(768, doc.length);
        assertEquals(768, query.length);
        assertTrue(Double.isFinite(GeminiDirectSdkVerificationTest.cos(doc, query)));
    }
}
