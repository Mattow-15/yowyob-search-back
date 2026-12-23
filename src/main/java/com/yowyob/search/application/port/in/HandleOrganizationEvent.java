package com.yowyob.search.application.port.in;

import java.util.Map;
import reactor.core.publisher.Mono;

/** Répercuter dans l'index un changement d'organisation annoncé par le Kernel. */
public interface HandleOrganizationEvent {

    /** @param type {@code DELETED} pour supprimer, toute autre valeur pour créer ou mettre à jour */
    Mono<Void> handle(String type, Map<String, Object> organization);
}
