package com.yowyob.search.infrastructure.adapter.in.web;

import com.yowyob.search.application.port.in.Geolocate;
import com.yowyob.search.domain.model.Distance;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.GeocodedAddress;
import com.yowyob.search.domain.model.IpLocation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Services géo utilitaires (sous {@code /api/geo}, donc soumis à l'auth kernel) : géocodage d'une
 * adresse, distance entre deux points, et localisation par IP. Pratiques pour un front
 * cartographique (Leaflet / Google Maps).
 */
@RestController
@RequestMapping("/api/geo")
public class GeoController {

    private final Geolocate geolocate;

    public GeoController(Geolocate geolocate) {
        this.geolocate = geolocate;
    }

    @GetMapping("/geocode")
    public Mono<ResponseEntity<GeocodedAddress>> geocode(@RequestParam("address") String address) {
        return geolocate.geocode(address)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    @GetMapping("/distance")
    public ResponseEntity<Distance> distance(
            @RequestParam double lat1, @RequestParam double lon1,
            @RequestParam double lat2, @RequestParam double lon2) {
        return ResponseEntity.ok(geolocate.distance(new GeoPoint(lat1, lon1), new GeoPoint(lat2, lon2)));
    }

    @GetMapping("/ip-location")
    public Mono<ResponseEntity<IpLocation>> ipLocation(
            @RequestParam(value = "ip", required = false) String ip,
            ServerWebExchange exchange) {
        String target = (ip != null && !ip.isBlank()) ? ip : ClientIp.of(exchange);
        return geolocate.locateIp(target).map(ResponseEntity::ok);
    }
}
