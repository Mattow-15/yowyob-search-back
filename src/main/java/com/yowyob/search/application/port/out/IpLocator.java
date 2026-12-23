package com.yowyob.search.application.port.out;

import com.yowyob.search.domain.model.IpLocation;
import reactor.core.publisher.Mono;

/** Localisation approximative d'une adresse IP par un service externe. */
public interface IpLocator {

    /** Localisation, ou vide si le service est indisponible. */
    Mono<IpLocation> locate(String ipAddress);
}
