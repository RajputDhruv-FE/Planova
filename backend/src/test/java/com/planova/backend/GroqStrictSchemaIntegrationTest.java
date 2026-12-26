package com.planova.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.model.ChatResponse;
import java.time.Duration;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@EnabledIfEnvironmentVariable(
        named = "RUN_GROQ_TESTS",
        matches = "true"
)
class GroqStrictSchemaIntegrationTest {

    static final String PROJECT_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectName": {
              "type": "string"
            },
            "tasks": {
              "type": "array",
              "items": {
                "type": "object",
                "properties": {
                  "title": {
                    "type": "string"
                  },
                  "description": {
                    "type": "string"
                  },
                  "estimatedDurationDays": {
                    "type": "integer"
                  }
                },
                "required": [
                  "title",
                  "description",
                  "estimatedDurationDays"
                ],
                "additionalProperties": false
              }
            }
          },
          "required": [
            "projectName",
            "tasks"
          ],
          "additionalProperties": false
        }
        """;

    @Autowired
    private ChatModel chatModel;

    record GeneratedTask(
            String title,
            String description,
            int estimatedDurationDays
    ) {}

    record GeneratedProjectPlan(
            String projectName,
            List<GeneratedTask> tasks
    ) {}
    @Test
    void testSpringAiWithExplicitSchema() throws Exception {

        ObjectMapper mapper = new ObjectMapper();

        // Validate schema locally before calling Groq
        assertTrue(mapper.readTree(PROJECT_SCHEMA).isObject());

        // Configure strict structured output
        OpenAiChatModel.ResponseFormat responseFormat =
                new OpenAiChatModel.ResponseFormat();

        responseFormat.setType(
                OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA
        );

        responseFormat.setJsonSchema(PROJECT_SCHEMA);
        responseFormat.setStrict(true);

        // Configure options for this specific request
        OpenAiChatOptions options =
                OpenAiChatOptions.builder()
                        .model("openai/gpt-oss-120b")
                        .responseFormat(responseFormat)
                        .timeout(Duration.ofSeconds(60))
                        .maxRetries(0)
                        .build();
        assertEquals(
                "openai/gpt-oss-120b",
                options.getModel()
        );

        System.out.println("MODEL: " + options.getModel());
        // Verify schema is present in request options
        assertNotNull(options.getResponseFormat());
        assertEquals(
                PROJECT_SCHEMA,
                options.getResponseFormat().getJsonSchema()
        );

        String instruction = """
            Create a project plan for building
            a college library management system.

            Generate exactly 3 tasks.

            Every task must contain:
            - A title
            - A description
            - A positive estimated duration in days
            """;

        Prompt prompt = new Prompt(instruction, options);

        ChatResponse response = chatModel.call(prompt);

        assertNotNull(response);
        assertNotNull(response.getResult());

        String rawResponse =
                response.getResult().getOutput().getText();

        assertNotNull(rawResponse);
        assertFalse(rawResponse.isBlank());

        System.out.println("\nSPRING AI STRICT JSON RESPONSE:");
        System.out.println(rawResponse);

        GeneratedProjectPlan plan = mapper.readValue(
                rawResponse,
                GeneratedProjectPlan.class
        );

        assertNotNull(plan);
        assertNotNull(plan.projectName());
        assertFalse(plan.projectName().isBlank());

        assertNotNull(plan.tasks());
        assertEquals(3, plan.tasks().size());

        for (GeneratedTask task : plan.tasks()) {

            assertNotNull(task.title());
            assertFalse(task.title().isBlank());

            assertNotNull(task.description());
            assertFalse(task.description().isBlank());

            assertTrue(task.estimatedDurationDays() > 0);
        }

        // Print actual API token consumption
        var usage = response.getMetadata().getUsage();

        System.out.println("\nTOKEN USAGE:");
        System.out.println(
                "Input tokens: " + usage.getPromptTokens()
        );
        System.out.println(
                "Output tokens: " + usage.getCompletionTokens()
        );
        System.out.println(
                "Total tokens: " + usage.getTotalTokens()
        );

        System.out.println("\nSTRICT SCHEMA TEST PASSED");
    }

}