
package com.planova.backend;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;


import com.planova.backend.ai.embedding.EmbeddingProvider;
import com.planova.backend.ai.embedding.GeminiEmbeddingProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfEnvironmentVariable(
        named = "RUN_PGVECTOR_TESTS",
        matches = "true"
)
class PgVectorIntegrationTest {

    private static final String MODEL =
            "gemini-embedding-001";

    private static final int DIMENSIONS = 768;

    private static final UUID PROJECT_A = UUID.randomUUID();
    private static final UUID PROJECT_B = UUID.randomUUID();
    private static final UUID EMPTY_PROJECT = UUID.randomUUID();

    private static final String TABLE =
            "pg_temp.planova_vector_verification";

    private static final String AUTH_DOCUMENT =
            "User authentication requires JWT tokens, " +
                    "password hashing and secure login.";

    private static final String RELATED_DOCUMENT =
            "Users sign in securely using hashed passwords " +
                    "and JSON Web Tokens.";

    private static final String UNRELATED_DOCUMENT =
            "Bananas and mangoes are tropical fruits " +
                    "grown in warm climates.";

    private static final String SEARCH_QUERY =
            "What are the login and authentication " +
                    "security requirements?";

    @Autowired
    private DataSource dataSource;

    @Autowired
    private EmbeddingProvider embeddingProvider;

    private Connection connection;

    private float[] authVector;
    private float[] relatedVector;
    private float[] unrelatedVector;
    private float[] queryVector;

    private record SearchResult(
            long id,
            UUID projectId,
            String content,
            double distance
    ) {}

    @BeforeAll
    void initialize() throws Exception {

        assertInstanceOf(
                GeminiEmbeddingProvider.class,
                embeddingProvider
        );

        connection = dataSource.getConnection();
        connection.setAutoCommit(true);

        try {
            createTemporaryTable();

            authVector = generateEmbedding(
                    AUTH_DOCUMENT,
                    false
            );

            relatedVector = generateEmbedding(
                    RELATED_DOCUMENT,
                    false
            );

            unrelatedVector = generateEmbedding(
                    UNRELATED_DOCUMENT,
                    false
            );

            queryVector = generateEmbedding(
                    SEARCH_QUERY,
                    true
            );

            insertVector(
                    1, PROJECT_A,
                    AUTH_DOCUMENT, authVector
            );

            insertVector(
                    2, PROJECT_A,
                    RELATED_DOCUMENT, relatedVector
            );

            insertVector(
                    3, PROJECT_A,
                    UNRELATED_DOCUMENT, unrelatedVector
            );

            // Deliberately store an exact query match
            // under another project to test isolation.
            insertVector(
                    4, PROJECT_B,
                    "Cross-project isolation fixture",
                    queryVector
            );

            System.out.println(
                    "\n=== PGVECTOR TEST FIXTURES READY ==="
            );

        } catch (Exception | AssertionError ex) {
            try {
                cleanup();
            } catch (SQLException cleanupError) {
                ex.addSuppressed(cleanupError);
            }

            throw ex;
        }
    }

    @Test
    @Order(1)
    @DisplayName("VEC-01: PostgreSQL connectivity")
    void verifyConnectivity() throws SQLException {

        assertNotNull(connection);
        assertFalse(connection.isClosed());
        assertTrue(connection.isValid(5));

        try (
                Statement statement =
                        connection.createStatement();

                ResultSet result =
                        statement.executeQuery("SELECT 1")
        ) {
            assertTrue(result.next());
            assertEquals(1, result.getInt(1));
        }
    }

    @Test
    @Order(2)
    @DisplayName("VEC-02: pgvector extension availability")
    void verifyExtension() throws SQLException {

        String sql = """
                SELECT extversion
                FROM pg_extension
                WHERE extname = 'vector'
                """;

        try (
                Statement statement =
                        connection.createStatement();

                ResultSet result =
                        statement.executeQuery(sql)
        ) {
            assertTrue(result.next());
            assertFalse(result.getString(1).isBlank());

            System.out.println(
                    "pgvector version: " +
                            result.getString(1)
            );
        }
    }

    @Test
    @Order(3)
    @DisplayName("VEC-03: Isolated temporary vector table")
    void verifyTemporaryTable() throws SQLException {

        String sql = """
                SELECT relpersistence
                FROM pg_class
                WHERE oid = to_regclass(
                    'pg_temp.planova_vector_verification'
                )
                """;

        try (
                Statement statement =
                        connection.createStatement();

                ResultSet result =
                        statement.executeQuery(sql)
        ) {
            assertTrue(result.next());

            // PostgreSQL uses 't' for temporary tables.
            assertEquals("t", result.getString(1));
        }
    }

    @Test
    @Order(4)
    @DisplayName("VEC-04: Real Gemini embeddings")
    void verifyRealEmbeddings() {

        validateVector(authVector);
        validateVector(relatedVector);
        validateVector(unrelatedVector);
        validateVector(queryVector);

        assertFalse(
                Arrays.equals(authVector, unrelatedVector)
        );
    }

    @Test
    @Order(5)
    @DisplayName("VEC-05: Store 768-dimensional vectors")
    void verifyStoredVectors() throws SQLException {

        String sql = """
                SELECT COUNT(*) AS total,
                       MIN(vector_dims(embedding)) AS min_dims,
                       MAX(vector_dims(embedding)) AS max_dims
                FROM
                """ + " " + TABLE;

        try (
                Statement statement =
                        connection.createStatement();

                ResultSet result =
                        statement.executeQuery(sql)
        ) {
            assertTrue(result.next());

            assertEquals(4, result.getInt("total"));

            assertEquals(
                    DIMENSIONS,
                    result.getInt("min_dims")
            );

            assertEquals(
                    DIMENSIONS,
                    result.getInt("max_dims")
            );
        }
    }

    @Test
    @Order(6)
    @DisplayName("VEC-06: Vector round-trip accuracy")
    void verifyRoundTrip() throws SQLException {

        Map<Long, float[]> expected = Map.of(
                1L, authVector,
                2L, relatedVector,
                3L, unrelatedVector,
                4L, queryVector
        );

        String sql =
                "SELECT id, embedding::text FROM " +
                        TABLE + " ORDER BY id";

        int checked = 0;

        try (
                Statement statement =
                        connection.createStatement();

                ResultSet result =
                        statement.executeQuery(sql)
        ) {
            while (result.next()) {

                long id = result.getLong(1);

                float[] stored =
                        parseVector(result.getString(2));

                assertNotNull(expected.get(id));

                assertArrayEquals(
                        expected.get(id),
                        stored,
                        0.000001f
                );

                checked++;
            }
        }

        assertEquals(4, checked);
    }

    @Test
    @Order(7)
    @DisplayName("VEC-07: Cosine distance correctness")
    void verifyCosineDistance() throws SQLException {

        String sql =
                "SELECT embedding <=> CAST(? AS vector) " +
                        "FROM " + TABLE + " WHERE id = ?";

        try (
                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {
            statement.setString(
                    1, toVectorLiteral(authVector)
            );

            statement.setLong(2, 1);

            try (ResultSet result =
                         statement.executeQuery()) {

                assertTrue(result.next());

                assertEquals(
                        0.0,
                        result.getDouble(1),
                        0.000001
                );
            }
        }

        List<SearchResult> results =
                search(PROJECT_A, queryVector, 3);

        Map<Long, float[]> originals = Map.of(
                1L, authVector,
                2L, relatedVector,
                3L, unrelatedVector
        );

        assertEquals(3, results.size());

        for (SearchResult result : results) {

            double expectedDistance =
                    1.0 - cosineSimilarity(
                            originals.get(result.id()),
                            queryVector
                    );

            assertEquals(
                    expectedDistance,
                    result.distance(),
                    0.00001
            );
        }
    }

    @Test
    @Order(8)
    @DisplayName("VEC-08: Semantic relevance ranking")
    void verifySemanticRanking() throws SQLException {

        List<SearchResult> results =
                search(PROJECT_A, queryVector, 3);

        assertEquals(3, results.size());

        Set<Long> topTwo = Set.of(
                results.get(0).id(),
                results.get(1).id()
        );

        assertEquals(Set.of(1L, 2L), topTwo);
        assertEquals(3L, results.get(2).id());

        assertTrue(
                results.get(0).distance()
                        <= results.get(1).distance()
        );

        assertTrue(
                results.get(1).distance()
                        < results.get(2).distance()
        );

        System.out.println(
                "\n=== SEMANTIC SEARCH RESULTS ==="
        );

        for (SearchResult result : results) {

            System.out.printf(
                    Locale.ROOT,
                    "ID=%d | distance=%.6f | " +
                            "similarity=%.6f | %s%n",
                    result.id(),
                    result.distance(),
                    1.0 - result.distance(),
                    result.content()
            );
        }
    }

    @Test
    @Order(9)
    @DisplayName("VEC-09: Top-K retrieval")
    void verifyTopK() throws SQLException {

        List<SearchResult> topOne =
                search(PROJECT_A, queryVector, 1);

        List<SearchResult> topTwo =
                search(PROJECT_A, queryVector, 2);

        List<SearchResult> all =
                search(PROJECT_A, queryVector, 10);

        assertEquals(1, topOne.size());
        assertEquals(2, topTwo.size());
        assertEquals(3, all.size());

        assertEquals(
                all.get(0).id(),
                topOne.get(0).id()
        );

        assertEquals(
                all.subList(0, 2),
                topTwo
        );
    }

    @Test
    @Order(10)
    @DisplayName("VEC-10: Project-specific filtering")
    void verifyProjectFiltering() throws SQLException {

        List<SearchResult> projectAResults =
                search(PROJECT_A, queryVector, 10);

        List<SearchResult> projectBResults =
                search(PROJECT_B, queryVector, 10);

        assertEquals(3, projectAResults.size());
        assertEquals(1, projectBResults.size());

        assertTrue(
                projectAResults.stream().allMatch(
                        result -> PROJECT_A.equals(
                                result.projectId()
                        )
                )
        );

        assertTrue(
                projectBResults.stream().allMatch(
                        result -> PROJECT_B.equals(
                                result.projectId()
                        )
                )
        );
    }

    @Test
    @Order(11)
    @DisplayName("VEC-11: Cross-project retrieval isolation")
    void verifyCrossProjectIsolation() throws SQLException {

        List<SearchResult> unrestricted =
                searchAll(queryVector, 1);

        assertEquals(1, unrestricted.size());

        // Without filtering, the other project's
        // exact-match fixture must rank first.
        assertEquals(
                4L,
                unrestricted.get(0).id()
        );

        assertEquals(
                0.0,
                unrestricted.get(0).distance(),
                0.000001
        );

        List<SearchResult> filtered =
                search(PROJECT_A, queryVector, 10);

        assertEquals(3, filtered.size());

        assertTrue(
                filtered.stream().noneMatch(
                        result ->
                                result.id() == 4L ||
                                        PROJECT_B.equals(
                                                result.projectId()
                                        )
                )
        );
    }

    @Test
    @Order(12)
    @DisplayName("VEC-12: Incorrect dimensions rejected")
    void verifyDimensionRejection() throws SQLException {

        SQLException insertionError = assertThrows(
                SQLException.class,
                () -> insertVector(
                        99,
                        PROJECT_A,
                        "Invalid dimension fixture",
                        new float[]{1.0f, 2.0f, 3.0f}
                )
        );

        assertEquals(
                "22000",
                insertionError.getSQLState()
        );

        SQLException searchError = assertThrows(
                SQLException.class,
                () -> search(
                        PROJECT_A,
                        new float[]{1.0f, 2.0f, 3.0f},
                        3
                )
        );

        assertEquals(
                "22000",
                searchError.getSQLState()
        );

        assertEquals(4, countRows());
    }

    @Test
    @Order(13)
    @DisplayName("VEC-13: Empty search results")
    void verifyEmptyResults() throws SQLException {

        List<SearchResult> results =
                search(EMPTY_PROJECT, queryVector, 5);

        assertNotNull(results);
        assertTrue(results.isEmpty());

        assertTrue(
                search(PROJECT_A, queryVector, 0)
                        .isEmpty()
        );
    }

    @Test
    @Order(14)
    @DisplayName("VEC-14: Temporary table cleanup")
    void verifyCleanup() throws SQLException {

        dropTemporaryTable();

        String sql = """
                SELECT to_regclass(
                    'pg_temp.planova_vector_verification'
                ) IS NULL
                """;

        try (
                Statement statement =
                        connection.createStatement();

                ResultSet result =
                        statement.executeQuery(sql)
        ) {
            assertTrue(result.next());
            assertTrue(result.getBoolean(1));
        }

        System.out.println(
                "\n=== TEMPORARY TABLE CLEANED UP ==="
        );
    }

    // --------------------------------------------------
    // Database helpers
    // --------------------------------------------------

    private void createTemporaryTable() throws SQLException {

        String sql = """
                CREATE TEMP TABLE planova_vector_verification (
                    id BIGINT PRIMARY KEY,
                    project_id UUID NOT NULL,
                    content TEXT NOT NULL,
                    embedding vector(768) NOT NULL
                ) ON COMMIT PRESERVE ROWS
                """;

        try (Statement statement =
                     connection.createStatement()) {

            statement.execute(sql);
        }
    }

    private void insertVector(
            long id,
            UUID projectId,
            String content,
            float[] vector
    ) throws SQLException {

        String sql =
                "INSERT INTO " + TABLE +
                        " (id, project_id, content, embedding) " +
                        "VALUES (?, ?, ?, CAST(? AS vector))";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, id);
            statement.setObject(2, projectId);
            statement.setString(3, content);

            statement.setString(
                    4, toVectorLiteral(vector)
            );

            assertEquals(1, statement.executeUpdate());
        }
    }

    private List<SearchResult> search(
            UUID projectId,
            float[] vector,
            int limit
    ) throws SQLException {

        String sql =
                "SELECT id, project_id, content, " +
                        "embedding <=> CAST(? AS vector) " +
                        "AS distance FROM " + TABLE +
                        " WHERE project_id = ? " +
                        "ORDER BY distance ASC, id ASC LIMIT ?";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(
                    1, toVectorLiteral(vector)
            );

            statement.setObject(2, projectId);
            statement.setInt(3, limit);

            return readResults(statement);
        }
    }

    private List<SearchResult> searchAll(
            float[] vector,
            int limit
    ) throws SQLException {

        String sql =
                "SELECT id, project_id, content, " +
                        "embedding <=> CAST(? AS vector) " +
                        "AS distance FROM " + TABLE +
                        " ORDER BY distance ASC, id ASC LIMIT ?";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(
                    1, toVectorLiteral(vector)
            );

            statement.setInt(2, limit);

            return readResults(statement);
        }
    }

    private List<SearchResult> readResults(
            PreparedStatement statement
    ) throws SQLException {

        List<SearchResult> results = new ArrayList<>();

        try (ResultSet result =
                     statement.executeQuery()) {

            while (result.next()) {

                double distance =
                        result.getDouble("distance");

                assertTrue(Double.isFinite(distance));

                assertTrue(
                        distance >= -0.000001 &&
                                distance <= 2.000001
                );

                results.add(new SearchResult(
                        result.getLong("id"),
                        result.getObject(
                                "project_id", UUID.class
                        ),
                        result.getString("content"),
                        distance
                ));
            }
        }

        return results;
    }

    private int countRows() throws SQLException {

        try (
                Statement statement =
                        connection.createStatement();

                ResultSet result =
                        statement.executeQuery(
                                "SELECT COUNT(*) FROM " +
                                        TABLE
                        )
        ) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }

    // --------------------------------------------------
    // Gemini embedding helpers
    // --------------------------------------------------

    private float[] generateEmbedding(String text, boolean query) {
        float[] vector = query ? embeddingProvider.embedQuery(text) : embeddingProvider.embedDocument(text);
        validateVector(vector);
        System.out.println((query ? "RETRIEVAL_QUERY" : "RETRIEVAL_DOCUMENT") + ": dimensions=" + vector.length);
        return vector;
    }

    private void validateVector(float[] vector) {

        assertNotNull(vector);
        assertEquals(DIMENSIONS, vector.length);

        double squaredNorm = 0.0;

        for (float value : vector) {

            assertTrue(Float.isFinite(value));

            squaredNorm += (double) value * value;
        }

        assertTrue(Double.isFinite(squaredNorm));
        assertTrue(squaredNorm > 0.0);
    }

    private String toVectorLiteral(float[] vector) {

        StringJoiner joiner =
                new StringJoiner(",", "[", "]");

        for (float value : vector) {
            joiner.add(Float.toString(value));
        }

        return joiner.toString();
    }

    private float[] parseVector(String literal) {

        assertTrue(literal.startsWith("["));
        assertTrue(literal.endsWith("]"));

        String[] components =
                literal.substring(
                        1, literal.length() - 1
                ).split(",");

        float[] vector =
                new float[components.length];

        for (int i = 0; i < components.length; i++) {
            vector[i] =
                    Float.parseFloat(components[i]);
        }

        return vector;
    }

    private double cosineSimilarity(
            float[] first,
            float[] second
    ) {

        assertEquals(first.length, second.length);

        double dot = 0.0;
        double normFirst = 0.0;
        double normSecond = 0.0;

        for (int i = 0; i < first.length; i++) {

            dot += (double) first[i] * second[i];

            normFirst +=
                    (double) first[i] * first[i];

            normSecond +=
                    (double) second[i] * second[i];
        }

        assertTrue(normFirst > 0.0);
        assertTrue(normSecond > 0.0);

        return dot /
                (Math.sqrt(normFirst) *
                        Math.sqrt(normSecond));
    }

    // --------------------------------------------------
    // Cleanup
    // --------------------------------------------------

    private void dropTemporaryTable() throws SQLException {

        if (connection != null &&
                !connection.isClosed()) {

            try (Statement statement =
                         connection.createStatement()) {

                statement.execute(
                        "DROP TABLE IF EXISTS " + TABLE
                );
            }
        }
    }

    @AfterAll
    void cleanup() throws SQLException {

        if (connection != null) {

            try {
                dropTemporaryTable();
            } finally {
                connection.close();
                connection = null;
            }
        }
    }
}
