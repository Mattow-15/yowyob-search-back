package com.yowyob.search.infrastructure.adapter.out.elasticsearch;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages de la recherche par le sens dans Elasticsearch (mêmes variables qu'auparavant).
 *
 * @param k             nombre de voisins à retourner.
 * @param numCandidates nombre de candidats explorés par shard (qualité/coût).
 * @param boost         poids du sens par rapport aux mots.
 * @param minSimilarity similarité cosinus minimale : en dessous, un voisin est hors sujet.
 */
@ConfigurationProperties(prefix = "yowyob.search.embedding")
public record KnnProperties(int k, int numCandidates, float boost, float minSimilarity) {

    public KnnProperties {
        if (k <= 0) {
            k = 20;
        }
        if (numCandidates <= 0) {
            numCandidates = 100;
        }
        if (boost <= 0) {
            boost = 2.0f;
        }
        if (minSimilarity <= 0) {
            minSimilarity = 0.35f;
        }
    }
}
