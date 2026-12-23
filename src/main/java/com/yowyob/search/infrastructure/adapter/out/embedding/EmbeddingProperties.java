package com.yowyob.search.infrastructure.adapter.out.embedding;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * D'où viennent les vecteurs : service externe s'il est activé, sinon modèle intégré, sinon rien
 * (recherche par mots seulement).
 *
 * @param enabled utilise le service externe {@code yowyob-embeddings}.
 * @param url     adresse de ce service.
 * @param local   modèle intégré au programme.
 */
@ConfigurationProperties(prefix = "yowyob.search.embedding")
public record EmbeddingProperties(boolean enabled, String url, @DefaultValue Local local) {

    public EmbeddingProperties {
        if (url == null || url.isBlank()) {
            url = "http://localhost:8000";
        }
    }

    /**
     * @param enabled       charge le modèle intégré au démarrage.
     * @param threads       threads de calcul par texte.
     * @param maxConcurrent textes vectorisés en même temps ; les autres attendent, pour que
     *                      l'indexation d'un gros lot ne prive pas les recherches de processeur.
     */
    public record Local(@DefaultValue("true") boolean enabled, @DefaultValue("1") int threads,
            @DefaultValue("2") int maxConcurrent) {
    }
}
