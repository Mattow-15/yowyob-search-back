package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.CrawlPlaces;
import com.yowyob.search.application.port.in.IndexDocuments;
import com.yowyob.search.application.port.out.PlaceSource;
import com.yowyob.search.application.settings.CrawlSettings;
import com.yowyob.search.domain.model.CrawlArea;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Orchestration du crawl : pour chaque ville et chaque type de lieu, interroge toutes les sources et
 * indexe le résultat. Une pause entre les appels respecte la politique d'usage des sources.
 */
public class CrawlService implements CrawlPlaces {

    private static final Logger LOGGER = LoggerFactory.getLogger(CrawlService.class);
    private static final Duration POLITENESS_DELAY = Duration.ofSeconds(2);

    private final List<PlaceSource> sources;
    private final IndexDocuments indexDocuments;
    private final CrawlSettings settings;

    public CrawlService(List<PlaceSource> sources, IndexDocuments indexDocuments, CrawlSettings settings) {
        this.sources = sources;
        this.indexDocuments = indexDocuments;
        this.settings = settings;
    }

    @Override
    public Mono<Long> crawl() {
        if (settings.tenantId() == null || settings.tenantId().isBlank()) {
            return Mono.error(new IllegalStateException("crawler.tenant-id requis pour crawler."));
        }
        LOGGER.info("Crawl démarré : {} ville(s) × {} type(s) de lieux", settings.areas().size(),
                settings.types().size());
        return Flux.fromIterable(settings.areas())
                .concatMap(area -> Flux.fromIterable(settings.types())
                        .concatMap(type -> crawl(area, type).delaySubscription(POLITENESS_DELAY)))
                .reduce(0L, Long::sum)
                .doOnSuccess(total -> LOGGER.info("Crawl terminé : {} document(s) indexé(s).", total));
    }

    private Mono<Long> crawl(CrawlArea area, String type) {
        return indexDocuments.indexAll(settings.tenantId(), settings.collection(),
                        Flux.fromIterable(sources).concatMap(source -> source.fetch(type, area)))
                .count()
                .doOnNext(count -> LOGGER.info("  {} / {} : {} indexé(s)", area.name(), type, count));
    }
}
