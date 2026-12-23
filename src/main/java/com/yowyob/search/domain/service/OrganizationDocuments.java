package com.yowyob.search.domain.service;

import com.yowyob.search.domain.model.PublicCollections;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Transforme les organisations du Kernel (formats variables) en objets à indexer. */
public final class OrganizationDocuments {

    private OrganizationDocuments() {
    }

    /** Organisation lue dans l'annuaire du Kernel (adresse imbriquée ou à plat). */
    public static Map<String, Object> fromDirectory(String id, String name, Map<String, Object> org) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("id",          id);
        doc.put("name",        name);
        doc.put("description", org.get("description"));
        doc.put("category",    org.get("category"));
        doc.put("email",       org.get("email"));
        doc.put("website",     org.get("website"));
        doc.put("phone",       firstNonNull(org.get("phoneNumber"), org.get("phone")));
        doc.put("collection",  PublicCollections.ORGANIZATION);
        doc.put("source",      "KERNEL_ORG");
        doc.put("indexedAt",   Instant.now().toString());

        // Adresse (champ imbriqué ou à plat)
        Object addressObj = org.get("address");
        if (addressObj instanceof Map<?, ?> addr) {
            doc.put("city",      addr.get("city"));
            doc.put("quartier",  addr.get("quartier"));
            Object lat = firstNonNull(addr.get("latitude"), addr.get("lat"));
            Object lon = firstNonNull(addr.get("longitude"), addr.get("lon"), addr.get("lng"));
            if (lat != null && lon != null) {
                Map<String, Object> location = new HashMap<>();
                location.put("lat", lat);
                location.put("lon", lon);
                doc.put("location", location);
            }
        } else {
            // Champs à plat
            doc.put("city",     org.get("city"));
            doc.put("quartier", org.get("quartier"));
            Object lat = firstNonNull(org.get("latitude"), org.get("lat"));
            Object lon = firstNonNull(org.get("longitude"), org.get("lon"), org.get("lng"));
            if (lat != null && lon != null) {
                Map<String, Object> location = new HashMap<>();
                location.put("lat", lat);
                location.put("lon", lon);
                doc.put("location", location);
            }
        }

        doc.values().removeIf(v -> v == null);
        return doc;
    }

    /** Organisation reçue par événement, complétée par sa fiche publique (nom, logo). */
    public static Map<String, Object> fromEvent(Map<String, Object> data) {
        Map<String, Object> doc = new HashMap<>(data);
        doc.put("source", "KERNEL_ORG");
        doc.put("indexedAt", Instant.now().toString());
        // Normalise les champs de coordonnées si présents sous d'autres noms
        remapField(doc, "lat", "latitude");
        remapField(doc, "lon", "longitude");
        remapField(doc, "lng", "longitude");
        return doc;
    }

    /** Fusionne la fiche publique (name, logoUrl) dans les données de l'événement. */
    public static Map<String, Object> enrich(Map<String, Object> data, Map<String, Object> branding) {
        Map<String, Object> enriched = new HashMap<>(data);
        // name : priorité au payload Kafka s'il est déjà renseigné
        if (!hasValue(enriched, "name") && hasValue(branding, "name")) {
            enriched.put("name", branding.get("name"));
        }
        if (hasValue(branding, "logoUrl")) {
            enriched.put("logoUrl", branding.get("logoUrl"));
        }
        return enriched;
    }

    public static String extractId(Map<String, Object> data) {
        for (String key : new String[]{"id", "organizationId", "orgId", "uuid"}) {
            Object v = data.get(key);
            if (v != null) return String.valueOf(v);
        }
        return null;
    }

    public static String extractName(Map<String, Object> org) {
        for (String key : new String[]{"title", "name", "displayName"}) {
            Object v = org.get(key);
            if (v instanceof String s && !s.isBlank()) return s;
        }
        return null;
    }

    public static boolean hasValue(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v != null && !String.valueOf(v).isBlank();
    }

    private static void remapField(Map<String, Object> doc, String from, String to) {
        if (doc.containsKey(from) && !doc.containsKey(to)) {
            doc.put(to, doc.remove(from));
        }
    }

    @SafeVarargs
    private static <T> T firstNonNull(T... values) {
        for (T v : values) {
            if (v != null) return v;
        }
        return null;
    }
}
