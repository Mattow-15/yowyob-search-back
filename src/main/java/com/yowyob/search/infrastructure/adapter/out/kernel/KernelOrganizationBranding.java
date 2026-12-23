package com.yowyob.search.infrastructure.adapter.out.kernel;

import com.yowyob.search.application.port.out.OrganizationBranding;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Fiche publique d'une organisation : {@code GET /api/public/organizations/{id}/branding} du Kernel. */
@Component
@ConditionalOnProperty(prefix = "kafka.org", name = "enabled", havingValue = "true")
public class KernelOrganizationBranding implements OrganizationBranding {

    private static final Logger LOGGER = LoggerFactory.getLogger(KernelOrganizationBranding.class);
    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {};

    private final WebClient webClient;
    private final String kernelBaseUrl;

    public KernelOrganizationBranding(WebClient.Builder builder,
            @Value("${yowyob.search.auth.kernel-base-url:https://kernel-core.yowyob.com}") String kernelBaseUrl) {
        this.webClient = builder.build();
        this.kernelBaseUrl = kernelBaseUrl.replaceAll("/$", "");
    }

    @Override
    public Mono<Map<String, Object>> find(String tenantId, String organizationId) {
        return webClient.get()
                .uri(kernelBaseUrl + "/api/public/organizations/" + organizationId + "/branding?tenantId=" + tenantId)
                .retrieve()
                .bodyToMono(MAP_TYPE)
                .timeout(Duration.ofSeconds(5))
                .onErrorResume(error -> {
                    LOGGER.warn("Fiche publique de l'organisation {} indisponible : {}", organizationId,
                            error.getMessage());
                    return Mono.empty();
                });
    }
}
