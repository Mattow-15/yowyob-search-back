package com.yowyob.search.application.port.out;

import java.util.Map;
import reactor.core.publisher.Flux;

/** Annuaire des organisations (Kernel). */
public interface OrganizationDirectory {

    /** Toutes les organisations, telles que renvoyées par l'annuaire. */
    Flux<Map<String, Object>> findAll();
}
