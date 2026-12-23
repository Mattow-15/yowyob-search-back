package com.yowyob.search.infrastructure.adapter.out.kernel;

import com.yowyob.search.application.port.out.OrganizationDirectory;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Lit les organisations du Kernel page par page (permission {@code READ_ORGANIZATIONS} requise). */
@Component
@ConditionalOnProperty(prefix = "kernel.sync", name = "enabled", havingValue = "true")
public class KernelOrganizationDirectory implements OrganizationDirectory {

    private static final Logger LOGGER = LoggerFactory.getLogger(KernelOrganizationDirectory.class);
    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {};

    private final KernelSyncProperties props;
    private final WebClient webClient;

    public KernelOrganizationDirectory(KernelSyncProperties props, WebClient.Builder builder) {
        this.props = props;
        this.webClient = builder.build();
    }

    @Override
    public Flux<Map<String, Object>> findAll() {
        return Flux.range(0, Integer.MAX_VALUE)
                .concatMap(page -> fetchPage(page))
                .takeWhile(page -> !page.isEmpty())
                .flatMap(page -> Flux.fromIterable(page));
    }

    private Mono<List<Map<String, Object>>> fetchPage(int page) {
        String url = props.kernelBaseUrl() + "/api/organizations?page=" + page + "&size=" + props.pageSize();
        return webClient.get()
                .uri(url)
                .header("X-Client-Id", props.clientId())
                .header("X-Api-Key", props.apiKey())
                .header("X-Tenant-Id", props.kernelTenantId())
                .header("Accept", "application/json")
                .retrieve()
                .bodyToMono(MAP_TYPE)
                .map(response -> extractOrgs(response))
                .onErrorResume(err -> {
                    LOGGER.error("Erreur fetch Kernel page {} : {}", page, err.getMessage());
                    return Mono.just(List.of()); // arrête la pagination
                });
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> extractOrgs(Map<String, Object> response) {
        // Format { data: [...], totalPages: N }
        if (response.containsKey("data") && response.get("data") instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        // Format Spring Page { content: [...], last: bool }
        if (response.containsKey("content") && response.get("content") instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        // Format { results: [...] }
        if (response.containsKey("results") && response.get("results") instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        LOGGER.warn("Format de réponse Kernel inattendu, clés : {}", response.keySet());
        return List.of();
    }
}
