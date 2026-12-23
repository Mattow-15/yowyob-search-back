package com.yowyob.search.application.port.in;

import reactor.core.publisher.Mono;

/** Remplir l'index avec des lieux externes. */
public interface CrawlPlaces {

    /** Lance un crawl complet et renvoie le nombre de documents indexés. */
    Mono<Long> crawl();
}
