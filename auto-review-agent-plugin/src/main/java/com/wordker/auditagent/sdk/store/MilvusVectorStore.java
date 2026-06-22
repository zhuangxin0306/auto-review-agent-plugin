package com.wordker.auditagent.sdk.store;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import com.wordker.auditagent.sdk.spi.store.VectorStore;
import io.milvus.v2.client.ConnectConfig;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.common.DataType;
import io.milvus.v2.common.IndexParam;
import io.milvus.v2.service.collection.request.AddFieldReq;
import io.milvus.v2.service.collection.request.CreateCollectionReq;
import io.milvus.v2.service.collection.request.HasCollectionReq;
import io.milvus.v2.service.collection.request.LoadCollectionReq;
import io.milvus.v2.service.vector.request.SearchReq;
import io.milvus.v2.service.vector.request.UpsertReq;
import io.milvus.v2.service.vector.request.data.FloatVec;
import io.milvus.v2.service.vector.response.SearchResp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MilvusVectorStore implements VectorStore {
    private final Options options;
    private final ObjectMapper objectMapper;
    private final Gson gson = new Gson();
    private volatile MilvusClientV2 client;
    private volatile boolean collectionReady;

    public MilvusVectorStore(Options options) {
        this(options, new ObjectMapper());
    }

    public MilvusVectorStore(Options options, ObjectMapper objectMapper) {
        this.options = options != null ? options : new Options();
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    public void ensureCollection() {
        if (collectionReady) {
            return;
        }
        synchronized (this) {
            if (collectionReady) {
                return;
            }
            Boolean exists = client().hasCollection(HasCollectionReq.builder()
                    .collectionName(options.collectionName())
                    .build());
            if (!Boolean.TRUE.equals(exists)) {
                CreateCollectionReq.CollectionSchema schema = client().createSchema();
                schema.addField(AddFieldReq.builder()
                        .fieldName("record_id")
                        .dataType(DataType.VarChar)
                        .maxLength(512)
                        .isPrimaryKey(Boolean.TRUE)
                        .autoID(Boolean.FALSE)
                        .build());
                schema.addField(AddFieldReq.builder().fieldName("tenant_id").dataType(DataType.VarChar).maxLength(255).build());
                schema.addField(AddFieldReq.builder().fieldName("source_type").dataType(DataType.VarChar).maxLength(255).build());
                schema.addField(AddFieldReq.builder().fieldName("source_id").dataType(DataType.VarChar).maxLength(512).build());
                schema.addField(AddFieldReq.builder().fieldName("title").dataType(DataType.VarChar).maxLength(1024).build());
                schema.addField(AddFieldReq.builder().fieldName("content").dataType(DataType.VarChar).maxLength(8192).build());
                schema.addField(AddFieldReq.builder().fieldName("embedding_model").dataType(DataType.VarChar).maxLength(255).build());
                schema.addField(AddFieldReq.builder().fieldName("scene").dataType(DataType.VarChar).maxLength(255).build());
                schema.addField(AddFieldReq.builder().fieldName("category").dataType(DataType.VarChar).maxLength(255).build());
                schema.addField(AddFieldReq.builder().fieldName("risk_type").dataType(DataType.VarChar).maxLength(255).build());
                schema.addField(AddFieldReq.builder().fieldName("language").dataType(DataType.VarChar).maxLength(64).build());
                schema.addField(AddFieldReq.builder().fieldName("severity").dataType(DataType.VarChar).maxLength(64).build());
                schema.addField(AddFieldReq.builder().fieldName("metadata_json").dataType(DataType.VarChar).maxLength(4096).build());
                schema.addField(AddFieldReq.builder()
                        .fieldName("embedding")
                        .dataType(DataType.FloatVector)
                        .dimension(options.dimensions())
                        .build());
                IndexParam indexParam = IndexParam.builder()
                        .fieldName("embedding")
                        .metricType(IndexParam.MetricType.COSINE)
                        .build();
                client().createCollection(CreateCollectionReq.builder()
                        .collectionName(options.collectionName())
                        .collectionSchema(schema)
                        .indexParams(List.of(indexParam))
                        .build());
            }
            client().loadCollection(LoadCollectionReq.builder()
                    .collectionName(options.collectionName())
                    .sync(Boolean.TRUE)
                    .build());
            collectionReady = true;
        }
    }

    @Override
    public void upsert(VectorRecord record) {
        ensureCollection();
        validateDimensions(record.vector());
        JsonObject row = new JsonObject();
        row.addProperty("record_id", trim(record.id(), 512));
        row.addProperty("tenant_id", trim(nullToEmpty(record.tenantId()), 255));
        row.addProperty("source_type", trim(nullToEmpty(record.sourceType()), 255));
        row.addProperty("source_id", trim(nullToEmpty(record.sourceId()), 512));
        row.addProperty("title", trim(nullToEmpty(record.title()), 1024));
        row.addProperty("content", trim(nullToEmpty(record.content()), 8192));
        row.addProperty("embedding_model", trim(nullToEmpty(record.model()), 255));
        row.addProperty("scene", trim(metadataValue(record, "scene"), 255));
        row.addProperty("category", trim(metadataValue(record, "category"), 255));
        row.addProperty("risk_type", trim(metadataValue(record, "riskType"), 255));
        row.addProperty("language", trim(metadataValue(record, "language"), 64));
        row.addProperty("severity", trim(metadataValue(record, "severity"), 64));
        row.addProperty("metadata_json", trim(metadataJson(record.metadata()), 4096));
        row.add("embedding", gson.toJsonTree(toFloatVector(record.vector())));
        client().upsert(UpsertReq.builder()
                .collectionName(options.collectionName())
                .data(List.of(row))
                .build());
    }

    @Override
    public List<VectorRecord> search(VectorSearchRequest request) {
        ensureCollection();
        validateDimensions(request.vector());
        SearchResp response = client().search(SearchReq.builder()
                .collectionName(options.collectionName())
                .annsField("embedding")
                .data(List.of(new FloatVec(toFloatVector(request.vector()))))
                .filter(filterExpression(request.tenantId(), request.model(), request.attributes()))
                .outputFields(List.of("record_id", "tenant_id", "source_type", "source_id",
                        "title", "content", "embedding_model", "metadata_json"))
                .limit(Math.max(1, request.limit()))
                .build());
        List<SearchResp.SearchResult> results = response.getSearchResults().isEmpty()
                ? List.of()
                : response.getSearchResults().get(0);
        return results.stream().map(this::toVectorRecord).toList();
    }

    private VectorRecord toVectorRecord(SearchResp.SearchResult result) {
        Map<String, Object> entity = result.getEntity();
        Map<String, Object> metadata = metadata(stringValue(entity.get("metadata_json")));
        metadata.put("semanticScore", result.getScore());
        return new VectorRecord(
                stringValue(entity.get("tenant_id")),
                stringValue(entity.get("record_id")),
                stringValue(entity.get("source_type")),
                stringValue(entity.get("source_id")),
                stringValue(entity.get("title")),
                stringValue(entity.get("content")),
                stringValue(entity.get("embedding_model")),
                List.of(),
                metadata);
    }

    private MilvusClientV2 client() {
        MilvusClientV2 existing = client;
        if (existing != null) {
            return existing;
        }
        synchronized (this) {
            if (client == null) {
                ConnectConfig.ConnectConfigBuilder builder = ConnectConfig.builder().uri(options.uri());
                if (options.token() != null && !options.token().isBlank()) {
                    builder.token(options.token());
                }
                client = new MilvusClientV2(builder.build());
            }
            return client;
        }
    }

    private void validateDimensions(List<Double> vector) {
        int actual = vector != null ? vector.size() : 0;
        if (actual != options.dimensions()) {
            throw new IllegalStateException("milvus dimension mismatch: expected "
                    + options.dimensions() + ", actual " + actual);
        }
    }

    private String filterExpression(String tenantId, String model, Map<String, Object> attributes) {
        List<String> expressions = new ArrayList<>();
        expressions.add("embedding_model == \"" + escapeMilvusString(model) + "\"");
        if (tenantId == null || tenantId.isBlank()) {
            appendAttributeFilters(expressions, attributes);
            return String.join(" && ", expressions);
        }
        String tenant = escapeMilvusString(tenantId);
        expressions.add("(tenant_id == \"" + tenant + "\" || tenant_id == \"\")");
        appendAttributeFilters(expressions, attributes);
        return String.join(" && ", expressions);
    }

    private void appendAttributeFilters(List<String> expressions, Map<String, Object> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return;
        }
        appendAttributeFilter(expressions, attributes, "scene", "scene");
        appendAttributeFilter(expressions, attributes, "category", "category");
        appendAttributeFilter(expressions, attributes, "riskType", "risk_type");
        appendAttributeFilter(expressions, attributes, "language", "language");
        appendAttributeFilter(expressions, attributes, "severity", "severity");
        appendAttributeFilter(expressions, attributes, "sourceType", "source_type");
    }

    private void appendAttributeFilter(List<String> expressions, Map<String, Object> attributes,
                                       String attributeKey, String fieldName) {
        Object value = attributes.get(attributeKey);
        if (value == null || String.valueOf(value).isBlank()) {
            return;
        }
        expressions.add(fieldName + " == \"" + escapeMilvusString(String.valueOf(value)) + "\"");
    }

    private String metadataValue(VectorRecord record, String key) {
        Object value = record.metadata().get(key);
        return value != null ? String.valueOf(value) : "";
    }

    private List<Float> toFloatVector(List<Double> vector) {
        List<Float> result = new ArrayList<>();
        for (Double value : vector) {
            result.add(value.floatValue());
        }
        return result;
    }

    private String metadataJson(Map<String, Object> metadata) {
        try {
            return objectMapper.writeValueAsString(metadata != null ? metadata : Map.of());
        } catch (Exception e) {
            return "{}";
        }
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

    private String escapeMilvusString(String value) {
        return nullToEmpty(value).replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String stringValue(Object value) {
        return value != null ? String.valueOf(value) : "";
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private String trim(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    public static class Options {
        private String uri = "http://localhost:19530";
        private String token = "";
        private String collectionName = "agent_vectors";
        private int dimensions = 128;

        public String uri() {
            return uri;
        }

        public Options uri(String uri) {
            this.uri = uri;
            return this;
        }

        public String token() {
            return token;
        }

        public Options token(String token) {
            this.token = token;
            return this;
        }

        public String collectionName() {
            return collectionName;
        }

        public Options collectionName(String collectionName) {
            this.collectionName = collectionName;
            return this;
        }

        public int dimensions() {
            return dimensions;
        }

        public Options dimensions(int dimensions) {
            this.dimensions = dimensions;
            return this;
        }
    }
}
