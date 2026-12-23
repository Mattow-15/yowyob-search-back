package com.yowyob.search.infrastructure.adapter.out.kernel;

import com.yowyob.search.application.port.out.ClientRegistry;
import com.yowyob.search.infrastructure.config.KernelAuthProperties;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

/** Valide un clientApplication auprès du Kernel : {@code GET /api/client-applications/me} (2xx = reconnu). */
@Component
@EnableConfigurationProperties(KernelAuthProperties.class)
public class KernelClientRegistry implements ClientRegistry {

    private static final Logger LOGGER = LoggerFactory.getLogger(KernelClientRegistry.class);

    private final WebClient webClient;

    public KernelClientRegistry(KernelAuthProperties properties, WebClient.Builder builder) {
        HttpClient httpClient = HttpClient.create().responseTimeout(Duration.ofSeconds(25));
        this.webClient = builder.baseUrl(properties.getKernelBaseUrl())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    @Override
    public Mono<Boolean> isRegistered(String clientId, String apiKey) {
        return webClient.get()
                .uri("/api/client-applications/me")
                .header("X-Client-Id", clientId)
                .header("X-Api-Key", apiKey)
                .retrieve()
                .toBodilessEntity()
                .map(response -> true)
                .onErrorResume(error -> {
                    LOGGER.warn("Kernel auth rejected client {}: {}", clientId, error.getMessage());
                    return Mono.just(false);
                });
    }
}
