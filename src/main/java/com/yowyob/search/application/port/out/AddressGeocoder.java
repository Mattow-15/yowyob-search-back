package com.yowyob.search.application.port.out;

import com.yowyob.search.domain.model.GeocodedAddress;
import reactor.core.publisher.Mono;

/** Géocodage d'une adresse par un service externe. */
public interface AddressGeocoder {

    /** Coordonnées de l'adresse, ou vide si inconnue ou service indisponible. */
    Mono<GeocodedAddress> geocode(String address);
}
