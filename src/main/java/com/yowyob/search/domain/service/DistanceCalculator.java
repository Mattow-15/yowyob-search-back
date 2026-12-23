package com.yowyob.search.domain.service;

import com.yowyob.search.domain.model.Distance;
import com.yowyob.search.domain.model.GeoPoint;

/** Distance grand-cercle (Haversine) entre deux points. */
public final class DistanceCalculator {

    private static final int EARTH_RADIUS_KM = 6371;
    private static final double MILES_PER_KM = 0.621371;

    private DistanceCalculator() {
    }

    public static Distance between(GeoPoint from, GeoPoint to) {
        double km = haversine(from.latitude(), from.longitude(), to.latitude(), to.longitude());
        return new Distance(km, km * MILES_PER_KM);
    }

    private static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                        * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
