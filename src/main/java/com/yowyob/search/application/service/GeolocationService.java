package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.Geolocate;
import com.yowyob.search.application.port.out.AddressGeocoder;
import com.yowyob.search.application.port.out.IpLocator;
import com.yowyob.search.application.settings.GeoSettings;
import com.yowyob.search.domain.model.Distance;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.GeocodedAddress;
import com.yowyob.search.domain.model.IpLocation;
import com.yowyob.search.domain.service.CityGazetteer;
import com.yowyob.search.domain.service.DistanceCalculator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import reactor.core.publisher.Mono;

/**
 * Géolocalisation avec cache mémoire : les villes connues répondent sans réseau, les services externes
 * ne servent qu'au reste. Une IP locale ou introuvable donne la position par défaut.
 */
public class GeolocationService implements Geolocate {

    private final AddressGeocoder addressGeocoder;
    private final IpLocator ipLocator;
    private final GeoSettings settings;
    private final Map<String, GeocodedAddress> addresses = new ConcurrentHashMap<>();
    private final Map<String, IpLocation> ipLocations = new ConcurrentHashMap<>();

    public GeolocationService(AddressGeocoder addressGeocoder, IpLocator ipLocator, GeoSettings settings) {
        this.addressGeocoder = addressGeocoder;
        this.ipLocator = ipLocator;
        this.settings = settings;
    }

    @Override
    public Mono<GeocodedAddress> geocode(String address) {
        if (address == null || address.isBlank()) {
            return Mono.empty();
        }
        String key = CityGazetteer.normalize(address);
        GeocodedAddress cached = addresses.get(key);
        if (cached != null) {
            return Mono.just(cached);
        }
        return CityGazetteer.find(address)
                .map(city -> Mono.just(new GeocodedAddress(address, city.latitude(), city.longitude())))
                .orElseGet(() -> addressGeocoder.geocode(address))
                .doOnNext(found -> addresses.put(key, found));
    }

    @Override
    public Mono<IpLocation> locateIp(String ipAddress) {
        if (isLocalOrEmpty(ipAddress)) {
            return Mono.just(defaultLocation());
        }
        IpLocation cached = ipLocations.get(ipAddress);
        if (cached != null) {
            return Mono.just(cached);
        }
        return ipLocator.locate(ipAddress)
                .defaultIfEmpty(defaultLocation())
                .doOnNext(location -> ipLocations.put(ipAddress, location));
    }

    @Override
    public Distance distance(GeoPoint from, GeoPoint to) {
        return DistanceCalculator.between(from, to);
    }

    private static boolean isLocalOrEmpty(String ip) {
        return ip == null || ip.isBlank() || ip.equals("127.0.0.1") || ip.equals("0:0:0:0:0:0:0:1")
                || ip.equals("::1");
    }

    private IpLocation defaultLocation() {
        return new IpLocation(settings.defaultPosition().latitude(), settings.defaultPosition().longitude(),
                "Douala", "Cameroon");
    }
}
