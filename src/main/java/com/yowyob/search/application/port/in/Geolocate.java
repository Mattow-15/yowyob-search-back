package com.yowyob.search.application.port.in;

import com.yowyob.search.domain.model.Distance;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.GeocodedAddress;
import com.yowyob.search.domain.model.IpLocation;
import reactor.core.publisher.Mono;

/** Situer une adresse ou un visiteur, mesurer une distance. */
public interface Geolocate {

    /** Coordonnées d'une adresse, ou vide si introuvable. */
    Mono<GeocodedAddress> geocode(String address);

    /** Position approximative d'une IP ; toujours une réponse (position par défaut en dernier recours). */
    Mono<IpLocation> locateIp(String ipAddress);

    Distance distance(GeoPoint from, GeoPoint to);
}
