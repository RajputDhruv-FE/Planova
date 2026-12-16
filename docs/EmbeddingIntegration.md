## v2.3 — Direct Gemini SDK (approved and locally verified)

Spring AI 2.0.3 remains the Groq chat integration. Gemini uses the direct Maven dependency `com.google.genai:google-genai:1.65.0`; remove `spring-ai-starter-model-google-genai-embedding`. The inspected Spring AI embedding implementation omitted retrieval task type from its SDK request; do not restore that adapter. Keep OpenAI embedding auto-configuration excluded. The approved adapter is `com.planova.backend.ai.embedding.EmbeddingProvider` with `embedDocument(String)` and `embedQuery(String)`, implemented by `GeminiEmbeddingProvider` and wired by `EmbeddingConfiguration`. Reuse existing local source; do not scaffold duplicate classes. Use explicit `RETRIEVAL_DOCUMENT` and `RETRIEVAL_QUERY`, model `gemini-embedding-001`, 768 dimensions and cosine distance. Validate finite components, exact length and nonzero norm. No provider fallback. Do not mix vectors produced with different retrieval configurations; re-embed incompatible chunks before activation.

Configuration (existing environment variables retained):

```yaml
planova:
  embedding:
    api-key: ${GEMINI_API_KEY:}
    model: ${EMBEDDING_MODEL:gemini-embedding-001}
    dimensions: ${EMBEDDING_DIMENSIONS:768}
    timeout-ms: 60000
```

Lazy client initialization; one SDK attempt, application maximum two retries for HTTP 500/502/503/504 with 250/500 ms delays. No automatic retry for 400/401/403/404/429 or timeout; reject invalid inputs locally and invalid responses without retry. Separate overall operation deadline remains unimplemented. Do not log keys or document content. Use synthetic/non-confidential data for free-tier verification. Account quota and deployment availability remain unverified.

## Regression commands (PowerShell, backend directory)

```powershell
$env:RUN_GEMINI_TESTS = "true"
$env:RUN_PGVECTOR_TESTS = "true"
$env:RUN_GROQ_TESTS = "true"
.\mvnw.cmd clean test-compile
.\mvnw.cmd "-Dtest=GeminiDirectSdkVerificationTest,GeminiEmbeddingIntegrationTest,PgVectorIntegrationTest" test
.\mvnw.cmd "-Dtest=GroqIntegrationTest,GroqStrictSchemaIntegrationTest#testSpringAiWithExplicitSchema" test
```

Use existing secure environment keys and running Docker database. Expected Gemini/SQL total 42 tests, no skips. Run GroqFailureHandlingTest separately with temporary mock key and restore original in finally. Check temporary table cleanup and actuator health. Live tests consume quota; do not run unnecessarily. No new application source is included in this documentation archive.
