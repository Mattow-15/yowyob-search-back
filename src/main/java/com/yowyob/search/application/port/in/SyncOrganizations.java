package com.yowyob.search.application.port.in;

import reactor.core.publisher.Mono;

/** Recopier les organisations du Kernel dans l'index. */
public interface SyncOrganizations {

    /** Lance une synchronisation complète et renvoie le nombre d'organisations indexées. */
    Mono<Long> sync();
}
