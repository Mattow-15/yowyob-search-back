package com.yowyob.search.domain.model;

/** Coordonnées d'une adresse géocodée. */
public record GeocodedAddress(String address, double latitude, double longitude) {
}
