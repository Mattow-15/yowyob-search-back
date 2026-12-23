package com.yowyob.search.application.settings;

import com.yowyob.search.domain.model.GeoPoint;

/** Réglages de la géolocalisation, fournis par la configuration. */
public record GeoSettings(boolean enabled, GeoPoint defaultPosition, double defaultRadiusKm) {
}
