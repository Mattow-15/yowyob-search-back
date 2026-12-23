package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.HandleOrganizationEvent;
import com.yowyob.search.application.port.in.IndexDocuments;
import com.yowyob.search.application.port.out.OrganizationBranding;
import com.yowyob.search.domain.model.PublicCollections;
import com.yowyob.search.domain.service.OrganizationDocuments;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

/** Applique à l'index les changements d'organisations annoncés par le Kernel. */
public class OrganizationEventService implements HandleOrganizationEvent {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrganizationEventService.class);
    private static final String DELETED = "DELETED";

    private final OrganizationBranding branding;
    private final IndexDocuments indexDocuments;
    private final String tenantId;

    public OrganizationEventService(OrganizationBranding branding, IndexDocuments indexDocuments, String tenantId) {
        this.branding = branding;
        this.indexDocuments = indexDocuments;
        this.tenantId = tenantId;
    }

    @Override
    public Mono<Void> handle(String type, Map<String, Object> organization) {
        String id = OrganizationDocuments.extractId(organization);
        if (id == null || id.isBlank()) {
            return Mono.error(new IllegalArgumentException("Champ 'id' manquant dans l'événement org"));
        }
        if (DELETED.equals(type)) {
            return indexDocuments.delete(tenantId, PublicCollections.ORGANIZATION, id)
                    .doOnSuccess(done -> LOGGER.info("Org supprimée de l'index : {}", id));
        }
        // L'événement ne contient pas toujours le nom : on le complète avec la fiche publique.
        return branding.find(tenantId, id)
                .map(sheet -> OrganizationDocuments.enrich(organization, sheet))
                .defaultIfEmpty(organization)
                .flatMap(enriched -> index(type, id, enriched));
    }

    private Mono<Void> index(String type, String id, Map<String, Object> organization) {
        if (!OrganizationDocuments.hasValue(organization, "name")) {
            LOGGER.debug("Org {} ignorée : pas de nom même après enrichissement", id);
            return Mono.empty();
        }
        return indexDocuments.index(tenantId, PublicCollections.ORGANIZATION, id,
                        OrganizationDocuments.fromEvent(organization))
                .doOnSuccess(saved -> LOGGER.info("Org indexée [{}] : {} ({})", type, organization.get("name"), id))
                .then();
    }
}
