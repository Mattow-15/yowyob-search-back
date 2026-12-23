package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.AuthenticateClient;
import com.yowyob.search.application.port.out.ClientRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import reactor.core.publisher.Mono;

/** Valide les applications clientes auprès du registre et retient les réponses positives un court instant. */
public class ClientAuthenticationService implements AuthenticateClient {

    private final ClientRegistry registry;
    private final Duration cacheTtl;
    private final Map<String, Instant> validatedUntil = new ConcurrentHashMap<>();

    public ClientAuthenticationService(ClientRegistry registry, Duration cacheTtl) {
        this.registry = registry;
        this.cacheTtl = cacheTtl;
    }

    @Override
    public Mono<Boolean> authenticate(String clientId, String apiKey) {
        String cacheKey = clientId + ' ' + apiKey;
        Instant until = validatedUntil.get(cacheKey);
        if (until != null && until.isAfter(Instant.now())) {
            return Mono.just(true);
        }
        return registry.isRegistered(clientId, apiKey)
                .doOnNext(registered -> {
                    if (registered) {
                        validatedUntil.put(cacheKey, Instant.now().plus(cacheTtl));
                    }
                });
    }
}
