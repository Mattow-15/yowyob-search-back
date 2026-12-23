package com.yowyob.search.domain.model;

import java.util.Locale;
import java.util.Set;

/** Collections visibles dans la recherche publique ; toutes les autres sont privées. */
public final class PublicCollections {

    /** Organisations du Kernel : mises en avant, et proposées quand rien d'autre ne correspond. */
    public static final String ORGANIZATION = "organization";

    public static final Set<String> ALL = Set.of(
            ORGANIZATION, "agency", "product", "products", "places", "listing", "listings", "services");

    private PublicCollections() {
    }

    public static boolean contains(String collection) {
        return ALL.contains(collection.toLowerCase(Locale.ROOT));
    }
}
