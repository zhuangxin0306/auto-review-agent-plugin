package com.wordker.auditagent.sdk.store;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import com.wordker.auditagent.sdk.spi.store.VectorStore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

public class PgVectorStore implements VectorStore {
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final Options options;
    private volatile boolean schemaReady;

    public PgVectorStore(DataSource dataSource, Options options) {
        this(dataSource, options, new ObjectMapper());
    }

    public PgVectorStore(DataSource dataSource, Options options, ObjectMapper objectMapper) {
        this.dataSource = dataSource;
        this.options = options != null ? options : new Options();
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    public void ensureSchema() {
        if (schemaReady) {
            return;
        }
        synchronized (this) {
            if (schemaReady) {
                return;
            }
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                if (options.createExtension()) {
                    statement.execute("CREATE EXTENSION IF NOT EXISTS vector");
                }
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS %s (
                          record_id VARCHAR(512) PRIMARY KEY,
                          tenant_id VARCHAR(255),
                          source_type VARCHAR(255),
                          source_id VARCHAR(512),
                          title TEXT,
                          content TEXT,
                          embedding_model VARCHAR(255) NOT NULL,
                          metadata_json TEXT,
                          embedding vector(%d) NOT NULL,
                          updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """.formatted(checkedTableName(), options.dimensions()));
                statement.execute("""
                        CREATE INDEX IF NOT EXISTS %s_embedding_idx
                        ON %s USING hnsw (embedding vector_cosine_ops)
                        """.formatted(checkedTableName(), checkedTableName()));
                statement.execute("""
                        CREATE INDEX IF NOT EXISTS %s_tenant_model_idx
                        ON %s (tenant_id, embedding_model)
                        """.formatted(checkedTableName(), checkedTableName()));
                schemaReady = true;
            } catch (Exception e) {
                throw new IllegalStateException("failed to initialize pgvector store", e);
            }
        }
    }

    @Override
    public void upsert(VectorRecord record) {
        ensureSchema();
        validateDimensions(record.vector());
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO %s (
                       record_id, tenant_id, source_type, source_id, title, content,
                       embedding_model, metadata_json, embedding, updated_at
                     )
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::vector, CURRENT_TIMESTAMP)
                     ON CONFLICT (record_id) DO UPDATE SET
                       tenant_id = EXCLUDED.tenant_id,
                       source_type = EXCLUDED.source_type,
                       source_id = EXCLUDED.source_id,
                       title = EXCLUDED.title,
                       content = EXCLUDED.content,
                       embedding_model = EXCLUDED.embedding_model,
                       metadata_json = EXCLUDED.metadata_json,
                       embedding = EXCLUDED.embedding,
                       updated_at = CURRENT_TIMESTAMP
                     """.formatted(checkedTableName()))) {
            statement.setString(1, record.id());
            statement.setString(2, blankToNull(record.tenantId()));
            statement.setString(3, record.sourceType());
            statement.setString(4, record.sourceId());
            statement.setString(5, record.title());
            statement.setString(6, record.content());
            statement.setString(7, record.model());
            statement.setString(8, metadataJson(record.metadata()));
            statement.setString(9, toVectorLiteral(record.vector()));
            statement.executeUpdate();
        } catch (Exception e) {
            throw new IllegalStateException("failed to upsert pgvector record " + record.id(), e);
        }
    }

    @Override
    public List<VectorRecord> search(VectorSearchRequest request) {
        ensureSchema();
        validateDimensions(request.vector());
        List<VectorRecord> records = new ArrayList<>();
        SqlFilter sqlFilter = sqlFilter(request.attributes());
        String sql = """
                SELECT record_id, tenant_id, source_type, source_id, title, content,
                       embedding_model, metadata_json, embedding::text AS embedding_text,
                       1 - (embedding <=> ?::vector) AS semantic_score
                FROM %s
                WHERE embedding_model = ?
                  AND (? IS NULL OR tenant_id = ? OR tenant_id IS NULL)
                %s
                ORDER BY embedding <=> ?::vector
                LIMIT ?
                """.formatted(checkedTableName(), sqlFilter.clause());
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            String vectorLiteral = toVectorLiteral(request.vector());
            String tenantId = blankToNull(request.tenantId());
            int index = 1;
            statement.setString(index++, vectorLiteral);
            statement.setString(index++, request.model());
            statement.setString(index++, tenantId);
            statement.setString(index++, tenantId);
            for (String value : sqlFilter.values()) {
                statement.setString(index++, value);
            }
            statement.setString(index++, vectorLiteral);
            statement.setInt(index, Math.max(1, request.limit()));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    records.add(toVectorRecord(resultSet));
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("failed to search pgvector store", e);
        }
        return records;
    }

    private SqlFilter sqlFilter(Map<String, Object> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return new SqlFilter("", List.of());
        }
        List<String> clauses = new ArrayList<>();
        List<String> values = new ArrayList<>();
        appendMetadataFilter(clauses, values, attributes, "scene");
        appendMetadataFilter(clauses, values, attributes, "category");
        appendMetadataFilter(clauses, values, attributes, "riskType");
        appendMetadataFilter(clauses, values, attributes, "language");
        appendMetadataFilter(clauses, values, attributes, "severity");
        Object sourceType = attributes.get("sourceType");
        if (hasFilterValue(sourceType)) {
            clauses.add("AND LOWER(source_type) = LOWER(?)");
            values.add(String.valueOf(sourceType));
        }
        return new SqlFilter(String.join("\n", clauses), values);
    }

    private void appendMetadataFilter(List<String> clauses, List<String> values,
                                      Map<String, Object> attributes, String key) {
        Object value = attributes.get(key);
        if (!hasFilterValue(value)) {
            return;
        }
        clauses.add("AND LOWER(metadata_json::jsonb ->> '" + key + "') = LOWER(?)");
        values.add(String.valueOf(value));
    }

    private boolean hasFilterValue(Object value) {
        return value != null && !String.valueOf(value).isBlank();
    }

    private VectorRecord toVectorRecord(ResultSet resultSet) throws Exception {
        Map<String, Object> metadata = metadata(resultSet.getString("metadata_json"));
        metadata.put("semanticScore", resultSet.getDouble("semantic_score"));
        return new VectorRecord(
                resultSet.getString("tenant_id"),
                resultSet.getString("record_id"),
                resultSet.getString("source_type"),
                resultSet.getString("source_id"),
                resultSet.getString("title"),
                resultSet.getString("content"),
                resultSet.getString("embedding_model"),
                parseVectorLiteral(resultSet.getString("embedding_text")),
                metadata);
    }

    private void validateDimensions(List<Double> vector) {
        int actual = vector != null ? vector.size() : 0;
        if (actual != options.dimensions()) {
            throw new IllegalStateException("pgvector dimension mismatch: expected "
                    + options.dimensions() + ", actual " + actual);
        }
    }

    private String metadataJson(Map<String, Object> metadata) throws Exception {
        return objectMapper.writeValueAsString(metadata != null ? metadata : Map.of());
    }

    private Map<String, Object> metadata(String json) {
        if (json == null || json.isBlank()) {
            return new HashMap<>();
        }
        try {
            return new HashMap<>(objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {}));
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private List<Double> parseVectorLiteral(String value) {
        if (value == null || value.length() < 2) {
            return List.of();
        }
        String inner = value.substring(1, value.length() - 1);
        if (inner.isBlank()) {
            return List.of();
        }
        List<Double> result = new ArrayList<>();
        for (String part : inner.split(",")) {
            result.add(Double.parseDouble(part.trim()));
        }
        return result;
    }

    private String toVectorLiteral(List<Double> vector) {
        return "[" + vector.stream().map(String::valueOf).reduce((left, right) -> left + "," + right).orElse("") + "]";
    }

    private String checkedTableName() {
        String tableName = options.tableName();
        if (tableName == null || !tableName.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalStateException("invalid pgvector table name: " + tableName);
        }
        return tableName;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private record SqlFilter(String clause, List<String> values) {
    }

    public static class Options {
        private String tableName = "agent_vectors";
        private int dimensions = 128;
        private boolean createExtension = true;

        public String tableName() {
            return tableName;
        }

        public Options tableName(String tableName) {
            this.tableName = tableName;
            return this;
        }

        public int dimensions() {
            return dimensions;
        }

        public Options dimensions(int dimensions) {
            this.dimensions = dimensions;
            return this;
        }

        public boolean createExtension() {
            return createExtension;
        }

        public Options createExtension(boolean createExtension) {
            this.createExtension = createExtension;
            return this;
        }
    }
}
