package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.IndexDocuments;
import com.yowyob.search.application.port.in.SyncOrganizations;
import com.yowyob.search.application.port.out.OrganizationDirectory;
import com.yowyob.search.domain.model.PublicCollections;
import com.yowyob.search.domain.service.OrganizationDocuments;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

/** Recopie les organisations de l'annuaire du Kernel dans l'index, sous un tenant donné. */
public class OrganizationSyncService implements SyncOrganizations {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrganizationSyncService.class);

    private final OrganizationDirectory directory;
    private final IndexDocuments indexDocuments;
    private final String targetTenantId;

    public OrganizationSyncService(OrganizationDirectory directory, IndexDocuments indexDocuments,
            String targetTenantId) {
        this.directory = directory;
        this.indexDocuments = indexDocuments;
        this.targetTenantId = targetTenantId;
    }

    @Override
    public Mono<Long> sync() {
        if (targetTenantId == null || targetTenantId.isBlank()) {
            return Mono.error(new IllegalStateException("kernel.sync.target-tenant-id requis."));
        }
        LOGGER.info("Sync Kernel → index démarré");
        return directory.findAll()
                .flatMapSequential(this::indexOrganization)
                .reduce(0L, Long::sum)
                .doOnSuccess(total -> LOGGER.info("Sync Kernel terminé : {} organisation(s) indexée(s).", total))
                .doOnError(error -> LOGGER.error("Sync Kernel en échec : {}", error.getMessage()));
    }

    private Mono<Long> indexOrganization(Map<String, Object> organization) {
        String id = OrganizationDocuments.extractId(organization);
        String name = OrganizationDocuments.extractName(organization);
        if (id == null || id.isBlank() || name == null || name.isBlank()) {
            LOGGER.debug("Organisation {} ignorée : pas d'identifiant ou pas de nom", id);
            return Mono.just(0L);
        }
        return indexDocuments.index(targetTenantId, PublicCollections.ORGANIZATION, id,
                        OrganizationDocuments.fromDirectory(id, name, organization))
                .map(saved -> 1L)
                .onErrorResume(error -> {
                    LOGGER.warn("Échec indexation organisation {} ({}) : {}", id, name, error.getMessage());
                    return Mono.just(0L);
                });
    }
}
