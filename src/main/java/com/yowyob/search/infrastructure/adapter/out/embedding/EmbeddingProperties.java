package com.yowyob.search.infrastructure.adapter.out.embedding;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Accès au service d'embeddings.
 *
 * @param enabled    active la vectorisation ; sinon la recherche se fait par mots seulement.
 * @param url        adresse du micro-service {@code yowyob-embeddings}.
 * @param dimensions taille des vecteurs, imposée par le modèle et le mapping Elasticsearch (384).
 */
@ConfigurationProperties(prefix = "yowyob.search.embedding")
public record EmbeddingProperties(boolean enabled, String url, int dimensions) {

    public EmbeddingProperties {
        if (url == null || url.isBlank()) {
            url = "http://localhost:8000";
        }
        if (dimensions <= 0) {
            dimensions = 384;
        }
    }
}
