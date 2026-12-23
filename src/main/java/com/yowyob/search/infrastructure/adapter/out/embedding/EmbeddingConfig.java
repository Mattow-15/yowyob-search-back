package com.yowyob.search.infrastructure.adapter.out.embedding;

import com.yowyob.search.application.port.out.EmbeddingGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Choisit la source des vecteurs : service externe, modèle intégré ou aucune. */
@Configuration
@EnableConfigurationProperties(EmbeddingProperties.class)
public class EmbeddingConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmbeddingConfig.class);
    private static final EmbeddingGenerator NONE = text -> Mono.empty();

    @Bean
    EmbeddingGenerator embeddingGenerator(EmbeddingProperties properties, WebClient.Builder builder) {
        if (properties.enabled()) {
            LOGGER.info("Embeddings : service externe {}", properties.url());
            return new HttpEmbeddingAdapter(properties, builder);
        }
        if (!properties.local().enabled()) {
            LOGGER.info("Embeddings : désactivés, recherche par mots seulement");
            return NONE;
        }
        try {
            long startedAt = System.currentTimeMillis();
            EmbeddingGenerator local = new LocalEmbeddingAdapter(
                    new OnnxSentenceEncoder(properties.local().threads()), properties.local().maxConcurrent());
            LOGGER.info("Embeddings : modèle intégré chargé en {} ms", System.currentTimeMillis() - startedAt);
            return local;
        } catch (Exception | LinkageError error) {
            // Bibliothèque native ou modèle inutilisable sur cette machine : l'API doit démarrer quand même.
            LOGGER.error("Embeddings : modèle intégré inutilisable, recherche par mots seulement", error);
            return NONE;
        }
    }
}
