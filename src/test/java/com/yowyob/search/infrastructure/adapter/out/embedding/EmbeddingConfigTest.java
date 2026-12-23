package com.yowyob.search.infrastructure.adapter.out.embedding;

import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.search.application.port.out.EmbeddingGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

class EmbeddingConfigTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(EmbeddingConfig.class, Web.class);

    @Test
    void usesBuiltInModelWhenExternalServiceIsOff() {
        context.withPropertyValues("yowyob.search.embedding.enabled=false").run(started ->
                assertThat(started.getBean(EmbeddingGenerator.class)).isInstanceOf(LocalEmbeddingAdapter.class));
    }

    @Test
    void prefersExternalServiceWhenEnabled() {
        context.withPropertyValues("yowyob.search.embedding.enabled=true").run(started ->
                assertThat(started.getBean(EmbeddingGenerator.class)).isInstanceOf(HttpEmbeddingAdapter.class));
    }

    @Test
    void canBeTurnedOffCompletely() {
        context.withPropertyValues("yowyob.search.embedding.local.enabled=false").run(started ->
                assertThat(started.getBean(EmbeddingGenerator.class).embed("texte").block()).isNull());
    }

    @Configuration
    static class Web {
        @Bean
        WebClient.Builder webClientBuilder() {
            return WebClient.builder();
        }
    }
}
