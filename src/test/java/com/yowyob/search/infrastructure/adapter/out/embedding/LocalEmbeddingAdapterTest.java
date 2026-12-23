package com.yowyob.search.infrastructure.adapter.out.embedding;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/** Fait tourner le vrai modèle embarqué dans le programme. */
class LocalEmbeddingAdapterTest {

    private static LocalEmbeddingAdapter adapter;

    @BeforeAll
    static void load() throws Exception {
        adapter = new LocalEmbeddingAdapter(new OnnxSentenceEncoder(1), 2);
    }

    @AfterAll
    static void close() {
        adapter.close();
    }

    @Test
    void placesCloseMeaningsNearEachOther() {
        assertThat(similarity("médicaments", "pharmacie")).isGreaterThan(similarity("médicaments", "football") + 0.3);
        assertThat(similarity("ordinateur portable", "laptop")).isGreaterThan(0.6);
    }

    @Test
    void handlesLongAndConcurrentTexts() {
        StepVerifier.create(Flux.range(0, 40).flatMap(i -> adapter.embed("banque à Douala ".repeat(i * 20 + 1))))
                .thenConsumeWhile(vector -> vector.length == OnnxSentenceEncoder.DIMENSIONS)
                .verifyComplete();
    }

    @Test
    void sendsNoTelemetryAndStaysOffline() {
        assertThat(System.getProperty("OPT_OUT_TRACKING")).isEqualTo("true");
        assertThat(ai.djl.util.Utils.isOfflineMode()).isTrue();
    }

    @Test
    void ignoresBlankText() {
        StepVerifier.create(adapter.embed("  ")).verifyComplete();
    }

    private static double similarity(String a, String b) {
        float[] x = adapter.embed(a).block();
        float[] y = adapter.embed(b).block();
        double dot = 0;
        double nx = 0;
        double ny = 0;
        for (int i = 0; i < x.length; i++) {
            dot += x[i] * y[i];
            nx += x[i] * x[i];
            ny += y[i] * y[i];
        }
        return dot / Math.sqrt(nx * ny);
    }
}
