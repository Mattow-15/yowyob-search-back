package com.yowyob.search.domain.model;

import java.time.Instant;
import java.util.Map;

/**
 * Document cherchable : n'importe quel objet poussé par un projet, rangé dans une {@code collection}
 * et cloisonné par {@code tenantId}. {@code content} = texte aplati de {@code source} ;
 * {@code vector} et {@code location} sont optionnels.
 */
public record SearchDocument(
        String tenantId,
        String collection,
        String externalId,
        String title,
        String content,
        Map<String, Object> source,
        float[] vector,
        GeoPoint location,
        Instant indexedAt) {

    /** Identifiant unique : pas de collision entre tenants ni entre collections. */
    public String id() {
        return tenantId + ":" + collection + ":" + externalId;
    }

    public SearchDocument withVector(float[] newVector) {
        return new SearchDocument(tenantId, collection, externalId, title, content, source, newVector, location,
                indexedAt);
    }
}
