package com.yowyob.search.application.port.in;

import reactor.core.publisher.Mono;

/** Vérifier qu'une application cliente a le droit d'appeler l'API. */
public interface AuthenticateClient {

    Mono<Boolean> authenticate(String clientId, String apiKey);
}
