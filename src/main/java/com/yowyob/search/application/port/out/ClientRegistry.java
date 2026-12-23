package com.yowyob.search.application.port.out;

import reactor.core.publisher.Mono;

/** Registre des applications clientes autorisées (tenu par le Kernel). */
public interface ClientRegistry {

    /** Vrai si le couple identifiant/clé est reconnu ; faux s'il est refusé ou si le registre est injoignable. */
    Mono<Boolean> isRegistered(String clientId, String apiKey);
}
