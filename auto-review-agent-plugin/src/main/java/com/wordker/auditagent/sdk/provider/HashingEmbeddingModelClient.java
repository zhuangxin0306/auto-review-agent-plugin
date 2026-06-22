package com.wordker.auditagent.sdk.provider;

import com.wordker.auditagent.sdk.spi.provider.EmbeddingModelClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

public class HashingEmbeddingModelClient implements EmbeddingModelClient {
    public static final String DEFAULT_MODEL = "hashing-embedding-v1";
    public static final int DEFAULT_DIMENSIONS = 128;

    private final int dimensions;

    public HashingEmbeddingModelClient() {
        this(DEFAULT_DIMENSIONS);
    }

    public HashingEmbeddingModelClient(int dimensions) {
        this.dimensions = dimensions > 0 ? dimensions : DEFAULT_DIMENSIONS;
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        double[] vector = new double[dimensions];
        String text = request.text() != null ? request.text() : "";
        for (String token : text.toLowerCase().split("[^\\p{IsHan}a-z0-9]+")) {
            if (token.length() < 2) {
                continue;
            }
            int index = Math.floorMod(hash(token), dimensions);
            vector[index] += 1.0d;
        }
        normalize(vector);
        List<Double> values = new ArrayList<>(dimensions);
        for (double value : vector) {
            values.add(value);
        }
        return new EmbeddingResult(modelName(request), values);
    }

    private String modelName(EmbeddingRequest request) {
        return request.model() != null && !request.model().isBlank() ? request.model() : DEFAULT_MODEL;
    }

    private int hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            int result = 0;
            for (int i = 0; i < 4; i++) {
                result = (result << 8) | (digest[i] & 0xff);
            }
            return result;
        } catch (Exception e) {
            return value.hashCode();
        }
    }

    private void normalize(double[] vector) {
        double sum = 0d;
        for (double value : vector) {
            sum += value * value;
        }
        double magnitude = Math.sqrt(sum);
        if (magnitude == 0d) {
            return;
        }
        for (int i = 0; i < vector.length; i++) {
            vector[i] = vector[i] / magnitude;
        }
    }
}
