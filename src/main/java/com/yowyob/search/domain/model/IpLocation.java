package com.yowyob.search.domain.model;

/** Localisation déduite d'une adresse IP (ou repli par défaut). */
public record IpLocation(Double latitude, Double longitude, String city, String country) {
}
