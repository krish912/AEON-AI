package com.aeon.core.entropy;

import jakarta.annotation.PreDestroy;
import org.mapdb.DB;
import org.mapdb.DBMaker;
import org.mapdb.HTreeMap;
import org.mapdb.Serializer;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.StructuredTaskScope;

@Service
public class SemanticAetherCache {

    public record CachedEntry(String normalizedPrompt, float[] embedding, String answer) implements Serializable {}
    public record CacheHit(String answer, String matchType, double similarity) {}

    private final EmbeddingModel embeddingModel;
    private final DB db;
    private final HTreeMap<String, CachedEntry> semanticStore;

    public SemanticAetherCache(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
        this.db = DBMaker.memoryDirectDB().make();
        this.semanticStore = db.hashMap("aeon_semantic_vectors", Serializer.STRING, Serializer.JAVA)
                .createOrOpen();
    }

    /**
     * Path A: Races Exact Hash Lookup against Semantic Vector Similarity (> 0.92)
     */
    public Optional<CacheHit> raceLookup(String rawPrompt) {
        if (semanticStore.isEmpty()) {
            return Optional.empty();
        }
        String normalized = normalize(rawPrompt);

        try (var scope = new StructuredTaskScope.ShutdownOnSuccess<CacheHit>()) {
            // Branch 1: Instant O(1) Exact Hash Lookup (< 1ms)
            scope.fork(() -> {
                CachedEntry exact = semanticStore.get(normalized);
                if (exact != null) {
                    return new CacheHit(exact.answer(), "AETHER_EXACT_CACHE", 1.0);
                }
                throw new IllegalStateException("Exact miss");
            });

            // Branch 2: Semantic Cosine Similarity Search (> 0.92)
            scope.fork(() -> {
                float[] queryVec = embeddingModel.embed(normalized);
                CacheHit bestMatch = null;
                double bestScore = 0.92;

                for (Map.Entry<String, CachedEntry> entry : semanticStore.entrySet()) {
                    double sim = cosineSimilarity(queryVec, entry.getValue().embedding());
                    if (sim > bestScore) {
                        bestScore = sim;
                        bestMatch = new CacheHit(entry.getValue().answer(), "AETHER_SEMANTIC_CACHE", sim);
                    }
                }
                if (bestMatch != null) {
                    return bestMatch;
                }
                throw new IllegalStateException("Semantic miss");
            });

            scope.join();
            return Optional.of(scope.result());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /**
     * Stores a verified response + embedding off-heap after a cache miss
     */
    public void store(String rawPrompt, String answer) {
        String normalized = normalize(rawPrompt);
        Thread.startVirtualThread(() -> {
            try {
                float[] vec = embeddingModel.embed(normalized);
                semanticStore.put(normalized, new CachedEntry(normalized, vec, answer));
            } catch (Exception ignored) {
            }
        });
    }

    private String normalize(String input) {
        return input == null ? "" : input.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    private double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) return 0.0;
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return (normA == 0.0 || normB == 0.0) ? 0.0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    @PreDestroy
    public void close() {
        if (db != null && !db.isClosed()) {
            db.close();
        }
    }
}