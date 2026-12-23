package com.yowyob.search.infrastructure.adapter.in.security;

import com.yowyob.search.application.port.in.AuthenticateClient;
import com.yowyob.search.infrastructure.config.KernelAuthProperties;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Tout appel sous {@code /api/**} doit présenter {@code X-Client-Id} + {@code X-Api-Key} d'une
 * application reconnue. Le reste ({@code /actuator/**}, documentation) est ouvert.
 */
@Component
public class ClientAuthWebFilter implements WebFilter {

    private final KernelAuthProperties properties;
    private final AuthenticateClient authenticateClient;

    public ClientAuthWebFilter(KernelAuthProperties properties, AuthenticateClient authenticateClient) {
        this.properties = properties;
        this.authenticateClient = authenticateClient;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (!properties.isEnabled() || !path.startsWith("/api/")) {
            return chain.filter(exchange);
        }
        String clientId = exchange.getRequest().getHeaders().getFirst("X-Client-Id");
        String apiKey = exchange.getRequest().getHeaders().getFirst("X-Api-Key");
        if (clientId == null || clientId.isBlank() || apiKey == null || apiKey.isBlank()) {
            return unauthorized(exchange, "Missing X-Client-Id or X-Api-Key");
        }
        return authenticateClient.authenticate(clientId, apiKey)
                .flatMap(authenticated -> authenticated
                        ? chain.filter(exchange)
                        : unauthorized(exchange, "Invalid client credentials"));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().add("Content-Type", "application/json");
        DataBuffer buffer = exchange.getResponse().bufferFactory()
                .wrap(("{\"error\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
