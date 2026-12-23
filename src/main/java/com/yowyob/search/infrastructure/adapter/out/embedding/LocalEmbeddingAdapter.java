package com.yowyob.search.infrastructure.adapter.out.embedding;

import com.yowyob.search.application.port.out.EmbeddingGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * Vecteurs calculés dans le programme, sans service externe. Le calcul se fait sur des threads dédiés
 * et en nombre limité. Un modèle absent ou en erreur ne bloque rien : la recherche se fait par mots.
 */
public class LocalEmbeddingAdapter implements EmbeddingGenerator, AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocalEmbeddingAdapter.class);

    private final OnnxSentenceEncoder encoder;
    private final Scheduler scheduler;

    LocalEmbeddingAdapter(OnnxSentenceEncoder encoder, int maxConcurrent) {
        this.encoder = encoder;
        this.scheduler = Schedulers.newBoundedElastic(Math.max(maxConcurrent, 1),
                Schedulers.DEFAULT_BOUNDED_ELASTIC_QUEUESIZE, "embedding");
    }

    @Override
    public Mono<float[]> embed(String text) {
        if (text == null || text.isBlank()) {
            return Mono.empty();
        }
        return Mono.fromCallable(() -> encoder.encode(text.trim()))
                .subscribeOn(scheduler)
                .onErrorResume(error -> {
                    LOGGER.warn("Vectorisation impossible, repli sur les mots : {}", error.toString());
                    return Mono.empty();
                });
    }

    @Override
    public void close() {
        scheduler.dispose();
        encoder.close();
    }
}
