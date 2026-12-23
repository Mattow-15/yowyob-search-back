package com.yowyob.search.application.port.out;

import java.util.Map;
import reactor.core.publisher.Mono;

/** Fiche publique d'une organisation (nom, logo). */
public interface OrganizationBranding {

    /** Fiche publique, ou vide si indisponible. */
    Mono<Map<String, Object>> find(String tenantId, String organizationId);
}
