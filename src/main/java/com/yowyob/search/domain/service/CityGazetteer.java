package com.yowyob.search.domain.service;

import com.yowyob.search.domain.model.GeoPoint;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Répertoire intégré des principales villes camerounaises. */
public final class CityGazetteer {

    /** Villes camerounaises connues → coordonnées. Réponse instantanée, sans appel réseau. */
    private static final Map<String, GeoPoint> CITIES = Map.ofEntries(
            Map.entry("douala", new GeoPoint(4.0511, 9.7679)),
            Map.entry("yaounde", new GeoPoint(3.8480, 11.5021)),
            Map.entry("bafoussam", new GeoPoint(5.4768, 10.4214)),
            Map.entry("bamenda", new GeoPoint(5.9597, 10.1459)),
            Map.entry("garoua", new GeoPoint(9.3017, 13.3921)),
            Map.entry("maroua", new GeoPoint(10.5910, 14.3158)),
            Map.entry("ngaoundere", new GeoPoint(7.3167, 13.5833)),
            Map.entry("bertoua", new GeoPoint(4.5772, 13.6846)),
            Map.entry("buea", new GeoPoint(4.1537, 9.2920)),
            Map.entry("limbe", new GeoPoint(4.0186, 9.2147)),
            Map.entry("kribi", new GeoPoint(2.9370, 9.9100)),
            Map.entry("ebolowa", new GeoPoint(2.9000, 11.1500)),
            Map.entry("dschang", new GeoPoint(5.4500, 10.0667)),
            Map.entry("kumba", new GeoPoint(4.6363, 9.4469)),
            Map.entry("edea", new GeoPoint(3.8000, 10.1333)),
            Map.entry("nkongsamba", new GeoPoint(4.9547, 9.9404)),
            Map.entry("foumban", new GeoPoint(5.7167, 10.9000)),
            Map.entry("tiko", new GeoPoint(4.0750, 9.3600)));

    private CityGazetteer() {
    }

    public static Optional<GeoPoint> find(String city) {
        return Optional.ofNullable(CITIES.get(normalize(city)));
    }

    /** Nom sans accents, en minuscules, espaces simplifiés. */
    public static String normalize(String input) {
        String n = Normalizer.normalize(input.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return n.replaceAll("\\s+", " ").trim();
    }
}
