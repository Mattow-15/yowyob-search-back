package com.yowyob.search.application.port.out;

import com.yowyob.search.domain.model.CrawlArea;
import java.util.Map;
import reactor.core.publisher.Flux;

/** Source externe de lieux (OpenStreetMap, Google Places…). */
public interface PlaceSource {

    /** Lieux d'un type dans une zone, prêts à indexer (chacun porte un {@code id}). Vide en cas de panne. */
    Flux<Map<String, Object>> fetch(String type, CrawlArea area);
}
