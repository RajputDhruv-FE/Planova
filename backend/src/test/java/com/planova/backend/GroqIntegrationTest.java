package com.planova.backend;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.ai.chat.client.ChatClient;
import java.util.List;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@EnabledIfEnvironmentVariable(
        named = "RUN_GROQ_TESTS",
        matches = "true"
)

class GroqIntegrationTest {

    @Autowired
    private ChatModel chatModel;
    @Autowired
    private ChatClient.Builder chatClientBuilder;

    @Test
    void testGroqConnection() {

        String prompt = """
                What is project management?
                Explain in one short sentence.
                """;

        String response = chatModel.call(prompt);

        assertNotNull(response);
        assertFalse(response.isBlank());

        System.out.println("\n========================");
        System.out.println("GROQ RESPONSE:");
        System.out.println(response);
        System.out.println("========================\n");
    }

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
    void testStructuredProjectPlan() {

        GeneratedProjectPlan plan = chatClientBuilder
                .build()
                .prompt()
                .user("""
                Create a project plan for building
                a college library management system.

                Requirements:
                - Generate exactly 3 tasks.
                - Every task must have a title.
                - Every task must have a description.
                - Every task must have a positive
                  estimated duration in days.
                """)
                .call()
                .entity(GeneratedProjectPlan.class);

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

        System.out.println("\n========================");
        System.out.println("GENERATED PROJECT PLAN:");
        System.out.println(plan.projectName());

        for (GeneratedTask task : plan.tasks()) {
            System.out.println("------------------------");
            System.out.println("Task: " + task.title());
            System.out.println(
                    "Description: " + task.description()
            );
            System.out.println(
                    "Duration: " +
                            task.estimatedDurationDays() + " days"
            );
        }

        System.out.println("========================\n");
    }
    @Test
    void testGroqStrictJsonSchema() throws Exception {

        String requestBody = """
        {
          "model": "openai/gpt-oss-120b",
          "messages": [
            {
              "role": "user",
              "content": "Generate exactly 3 tasks for a college library management system. Use positive durations in days."
            }
          ],
          "response_format": {
            "type": "json_schema",
            "json_schema": {
              "name": "project_plan",
              "strict": true,
              "schema": {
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
            }
          }
        }
        """;

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        "https://api.groq.com/openai/v1/chat/completions"
                ))
                .timeout(Duration.ofSeconds(60))
                .header(
                        "Authorization",
                        "Bearer " + System.getenv("GROQ_API_KEY")
                )
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(200, response.statusCode(), response.body());

        ObjectMapper mapper = new ObjectMapper();

        String content = mapper.readTree(response.body())
                .path("choices")
                .path(0)
                .path("message")
                .path("content")
                .asText();

        GeneratedProjectPlan plan = mapper.readValue(
                content,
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

        System.out.println("\n========================");
        System.out.println("STRICT JSON RESPONSE:");
        System.out.println(
                mapper.writerWithDefaultPrettyPrinter()
                        .writeValueAsString(plan)
        );
        System.out.println("========================\n");
    }
}