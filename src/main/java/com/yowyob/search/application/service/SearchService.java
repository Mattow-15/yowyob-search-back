package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.Geolocate;
import com.yowyob.search.application.port.in.SearchDocuments;
import com.yowyob.search.application.port.out.DocumentSearch;
import com.yowyob.search.application.port.out.EmbeddingGenerator;
import com.yowyob.search.application.settings.GeoSettings;
import com.yowyob.search.domain.model.DocumentPage;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.PublicCollections;
import com.yowyob.search.domain.model.SearchCriteria;
import com.yowyob.search.domain.model.SearchDocument;
import com.yowyob.search.domain.model.SearchQuery;
import com.yowyob.search.domain.service.KeywordParser;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Recherche hybride cloisonnée par tenant : par mots, par sens et par proximité.
 *
 * <p>La saisie est analysée par {@link KeywordParser} (ville, intention de proximité). Un centre
 * géographique est résolu depuis les coordonnées explicites, une ville ou l'IP (« près de moi ») ; il
 * déclenche un filtre et un tri par distance. Chaque brique est optionnelle : sans vecteur, recherche
 * par mots seule ; sans position, recherche globale.
 */
public class SearchService implements SearchDocuments {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;
    private static final int MAX_LIST_SIZE = 500;
    /** Profondeur maximale de pagination (page + 1) × taille. */
    private static final int MAX_LIST_DEPTH = 10_000;
    /** Collections consultables par identifiant, dans l'ordre de priorité. */
    private static final List<String> DETAIL_COLLECTIONS =
            List.of("places", PublicCollections.ORGANIZATION, "agency", "products", "product", "services");

    /**
     * La recherche publique ne porte que sur les collections publiques ({@link PublicCollections}) :
     * organisations, agences, produits, lieux, services. Elles sont faites pour être vues, et chacune
     * vit dans l'espace de son entreprise ; on les cherche donc dans toutes les entreprises
     * ({@code null} = sans filtre d'espace). Le noyau n'y envoie que ce qui est public (produit à la
     * vente, organisation validée, agence active) ; le reste part dans des collections privées.
     */
    private static final String ALL_TENANTS = null;

    private final DocumentSearch documentSearch;
    private final EmbeddingGenerator embeddingGenerator;
    private final Geolocate geolocate;
    private final KeywordParser keywordParser;
    private final GeoSettings geoSettings;

    public SearchService(DocumentSearch documentSearch, EmbeddingGenerator embeddingGenerator, Geolocate geolocate,
            KeywordParser keywordParser, GeoSettings geoSettings) {
        this.documentSearch = documentSearch;
        this.embeddingGenerator = embeddingGenerator;
        this.geolocate = geolocate;
        this.keywordParser = keywordParser;
        this.geoSettings = geoSettings;
    }

    @Override
    public Flux<SearchDocument> search(SearchQuery request) {
        boolean oneCollection = request.collection() != null && !request.collection().isBlank();
        if (oneCollection && !PublicCollections.contains(request.collection())) {
            return Flux.empty();
        }
        Set<String> collections = oneCollection ? Set.of(request.collection()) : PublicCollections.ALL;
        KeywordParser.ParsedQuery parsed = keywordParser.parse(request.rawQuery());
        int page = Math.max(request.page(), 0);
        int size = request.size() <= 0 ? DEFAULT_SIZE : Math.min(request.size(), MAX_SIZE);
        double radiusKm = resolveRadius(request, parsed);

        return Mono.zip(optional(resolveCenter(request, parsed)), optional(embeddingGenerator.embed(parsed.query())))
                .flatMapMany(resolved -> {
                    GeoPoint center = resolved.getT1().orElse(null);
                    SearchCriteria criteria = new SearchCriteria(ALL_TENANTS, collections, parsed.query(),
                            parsed.accentedTerms(), PublicCollections.ORGANIZATION, center, radiusKm,
                            resolved.getT2().orElse(null), page, size);
                    // Rien trouvé : on propose les organisations du Kernel, les plus proches d'abord.
                    return documentSearch.search(criteria)
                            .switchIfEmpty(documentSearch.browse(ALL_TENANTS, PublicCollections.ORGANIZATION,
                                    center, size));
                });
    }

    @Override
    public Flux<String> suggest(String tenantId, String input, int size) {
        if (input == null || input.isBlank()) {
            return Flux.empty();
        }
        return search(SearchQuery.of(tenantId, input, null, 0, size))
                .mapNotNull(SearchDocument::title)
                .filter(title -> !title.isBlank())
                .distinct();
    }

    @Override
    public Mono<SearchDocument> findByExternalId(String tenantId, String externalId) {
        return documentSearch.findFirst(ALL_TENANTS, DETAIL_COLLECTIONS, externalId);
    }

    @Override
    public Mono<DocumentPage> list(String tenantId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.clamp(size, 1, MAX_LIST_SIZE);
        if ((safePage + 1L) * safeSize > MAX_LIST_DEPTH) {
            return Mono.just(new DocumentPage(0, List.of()));
        }
        return documentSearch.list(ALL_TENANTS, PublicCollections.ALL, safePage, safeSize);
    }

    private Mono<GeoPoint> resolveCenter(SearchQuery request, KeywordParser.ParsedQuery parsed) {
        if (!geoSettings.enabled()) {
            return Mono.empty();
        }
        if (request.lat() != null && request.lon() != null) {
            return Mono.just(new GeoPoint(request.lat(), request.lon()));
        }
        String city = (request.city() != null && !request.city().isBlank()) ? request.city() : parsed.city();
        if (city != null && !city.isBlank()) {
            return geolocate.geocode(city).map(found -> new GeoPoint(found.latitude(), found.longitude()));
        }
        if (parsed.proximity() && request.ipAddress() != null && !request.ipAddress().isBlank()) {
            return geolocate.locateIp(request.ipAddress())
                    .filter(found -> found.latitude() != null && found.longitude() != null)
                    .map(found -> new GeoPoint(found.latitude(), found.longitude()));
        }
        return Mono.empty();
    }

    private double resolveRadius(SearchQuery request, KeywordParser.ParsedQuery parsed) {
        if (request.radiusKm() != null && request.radiusKm() > 0) {
            return request.radiusKm();
        }
        if (parsed.proximityRadiusKm() != null && parsed.proximityRadiusKm() > 0) {
            return parsed.proximityRadiusKm();
        }
        return geoSettings.defaultRadiusKm();
    }

    private static <T> Mono<Optional<T>> optional(Mono<T> source) {
        return source.map(Optional::of).defaultIfEmpty(Optional.empty());
    }
}
