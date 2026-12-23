package com.yowyob.search.infrastructure.adapter.out.elasticsearch;

import co.elastic.clients.elasticsearch.ElasticsearchAsyncClient;
import co.elastic.clients.elasticsearch.cat.health.HealthRecord;
import co.elastic.clients.transport.ElasticsearchTransport;
import java.util.List;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.ReactiveHealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

/**
 * Santé d'Elasticsearch, à la place de l'indicateur de Spring Boot (remplacé grâce au nom du bean).
 * Celui-ci lit {@code _cluster/health} avec un client qui exige un champ absent des serveurs
 * antérieurs à 8.16 : le service serait annoncé DOWN alors que la recherche fonctionne.
 */
@Configuration
public class ElasticsearchHealthConfig {

    @Bean
    public ReactiveHealthIndicator elasticsearchHealthIndicator(ElasticsearchTransport transport) {
        ElasticsearchAsyncClient client = new ElasticsearchAsyncClient(transport);
        return () -> Mono.fromFuture(() -> client.cat().health())
                .map(response -> toHealth(response.valueBody()))
                .onErrorResume(error -> Mono.just(Health.down(error).build()));
    }

    static Health toHealth(List<HealthRecord> records) {
        String status = records.isEmpty() ? null : records.getFirst().status();
        if (status == null) {
            return Health.unknown().build();
        }
        return ("red".equalsIgnoreCase(status) ? Health.outOfService() : Health.up())
                .withDetail("status", status).build();
    }
}
