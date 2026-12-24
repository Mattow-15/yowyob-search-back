package com.yowyob.search.infrastructure.adapter.out.elasticsearch;

import co.elastic.clients.elasticsearch._types.GeoLocation;
import co.elastic.clients.elasticsearch._types.KnnSearch;
import co.elastic.clients.elasticsearch._types.LatLonGeoLocation;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.yowyob.search.application.port.out.DocumentSearch;
import com.yowyob.search.domain.model.DocumentPage;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.SearchCriteria;
import com.yowyob.search.domain.model.SearchDocument;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.client.elc.NativeQueryBuilder;
import org.springframework.data.elasticsearch.core.ReactiveElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Traduit les critères métier en requêtes Elasticsearch : mots (edge-ngram), sens (kNN) et proximité.
 * Le filtre {@code tenantId} s'applique dès qu'une entreprise est donnée. La recherche publique n'en
 * donne pas ({@code null}) : elle ne lit que les collections publiques, de toutes les entreprises.
 */
@Component
@EnableConfigurationProperties(KnnProperties.class)
public class ElasticsearchDocumentSearch implements DocumentSearch {

    private static final float TITLE_BOOST = 4.0f;
    private static final float CONTENT_BOOST = 1.5f;
    private static final float FAVORED_BOOST = 10.0f;

    private final ReactiveElasticsearchOperations operations;
    private final SearchDocRepository repository;
    private final KnnProperties knnSettings;

    public ElasticsearchDocumentSearch(ReactiveElasticsearchOperations operations, SearchDocRepository repository,
            KnnProperties knnSettings) {
        this.operations = operations;
        this.repository = repository;
        this.knnSettings = knnSettings;
    }

    @Override
    public Flux<SearchDocument> search(SearchCriteria criteria) {
        NativeQueryBuilder builder = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> {
                    if (criteria.tenantId() != null) {
                        b.filter(tenant(criteria.tenantId()));
                    }
                    b.filter(collections(criteria.collections()));
                    b.filter(hasTitle());
                    if (criteria.center() != null) {
                        b.filter(withinOrUnplaced(criteria.center(), criteria.radiusKm()));
                    }
                    b.must(words(criteria));
                    b.should(s -> s.term(t -> t.field("collection").value(criteria.favoredCollection())
                            .boost(FAVORED_BOOST)));
                    return b;
                }))
                .withPageable(PageRequest.of(criteria.page(), criteria.size()));
        if (criteria.vector() != null) {
            builder.withKnnSearches(nearestMeanings(criteria));
        }
        return fetch(closestFirst(builder, criteria.center()));
    }

    @Override
    public Flux<SearchDocument> browse(String tenantId, String collection, GeoPoint center, int size) {
        NativeQueryBuilder builder = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> b
                        .filter(tenantOrAll(tenantId))
                        .filter(collections(Set.of(collection)))
                        .filter(hasTitle())
                        .must(m -> m.matchAll(all -> all))))
                .withPageable(PageRequest.of(0, size));
        return fetch(closestFirst(builder, center));
    }

    @Override
    public Mono<DocumentPage> list(String tenantId, Set<String> collections, int page, int size) {
        NativeQuery query = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> b
                        .filter(tenantOrAll(tenantId))
                        .filter(collections(collections))
                        .filter(hasTitle())))
                .withSort(s -> s.field(f -> f.field("externalId").order(SortOrder.Asc)))
                .withPageable(PageRequest.of(page, size))
                .withTrackTotalHits(true)
                .build();
        return operations.searchForHits(query, SearchDoc.class)
                .flatMap(hits -> hits.getSearchHits()
                        .map(hit -> hit.getContent().toDocument())
                        .collectList()
                        .map(documents -> new DocumentPage(hits.getTotalHits(), documents)));
    }

    @Override
    public Mono<SearchDocument> findFirst(String tenantId, List<String> collections, String externalId) {
        if (tenantId == null) {
            // Toutes les entreprises : l'identifiant du document contient l'espace, on cherche donc
            // par identifiant externe, dans l'ordre de priorité des collections.
            NativeQuery query = NativeQuery.builder()
                    .withQuery(q -> q.bool(b -> b
                            .filter(f -> f.term(t -> t.field("externalId").value(externalId)))
                            .filter(collections(Set.copyOf(collections)))))
                    .withPageable(PageRequest.of(0, collections.size()))
                    .build();
            return operations.search(query, SearchDoc.class)
                    .map(SearchHit::getContent)
                    .collectList()
                    .flatMap(found -> Mono.justOrEmpty(found.stream()
                            .min(java.util.Comparator.comparingInt(doc -> collections.indexOf(doc.collection())))
                            .map(SearchDoc::toDocument)));
        }
        return repository.findAllById(collections.stream()
                        .map(collection -> SearchDoc.documentId(tenantId, collection, externalId)).toList())
                .next()
                .map(SearchDoc::toDocument);
    }

    private Flux<SearchDocument> fetch(NativeQueryBuilder builder) {
        return operations.search(builder.build(), SearchDoc.class)
                .map(SearchHit::getContent)
                .map(SearchDoc::toDocument);
    }

    /** Au moins un mot doit correspondre ; sans mot, tout correspond. */
    private static Query words(SearchCriteria criteria) {
        if (criteria.text() == null || criteria.text().isBlank()) {
            return Query.of(q -> q.matchAll(all -> all));
        }
        return Query.of(q -> q.bool(b -> {
            b.should(match("title", criteria.text(), TITLE_BOOST), match("content", criteria.text(), CONTENT_BOOST));
            if (!criteria.accentedTerms().isEmpty()) {
                b.should(match("title", criteria.accentedTerms(), TITLE_BOOST),
                        match("content", criteria.accentedTerms(), CONTENT_BOOST));
            }
            return b.minimumShouldMatch("1");
        }));
    }

    private KnnSearch nearestMeanings(SearchCriteria criteria) {
        List<Query> filters = new ArrayList<>();
        if (criteria.tenantId() != null) {
            filters.add(tenant(criteria.tenantId()));
        }
        filters.add(collections(criteria.collections()));
        if (criteria.center() != null) {
            filters.add(withinOrUnplaced(criteria.center(), criteria.radiusKm()));
        }
        return KnnSearch.of(knn -> knn
                .field("textVector")
                .queryVector(toList(criteria.vector()))
                .k(knnSettings.k())
                .numCandidates(knnSettings.numCandidates())
                .boost(knnSettings.boost())
                .similarity(knnSettings.minSimilarity())
                .filter(filters));
    }

    private static NativeQueryBuilder closestFirst(NativeQueryBuilder builder, GeoPoint center) {
        if (center != null) {
            builder.withSort(s -> s.geoDistance(gd -> gd
                    .field("location")
                    .location(geoLocation(center))
                    .order(SortOrder.Asc)));
        }
        return builder;
    }

    private static Query match(String field, String text, float boost) {
        return Query.of(q -> q.match(m -> m.field(field).query(text).boost(boost)));
    }

    private static Query tenant(String tenantId) {
        return Query.of(q -> q.term(t -> t.field("tenantId").value(tenantId)));
    }

    private static Query collections(Set<String> collections) {
        return Query.of(q -> q.bool(b -> {
            collections.forEach(collection -> b.should(s -> s.term(t -> t.field("collection").value(collection))));
            return b.minimumShouldMatch("1");
        }));
    }

    /** Écarte les documents sans titre, inaffichables. */
    private static Query hasTitle() {
        return Query.of(q -> q.exists(e -> e.field("title")));
    }

    /** Filtre d'espace, ou aucun ({@code null} = toutes les entreprises). */
    private static Query tenantOrAll(String tenantId) {
        return tenantId == null ? Query.of(q -> q.matchAll(all -> all)) : tenant(tenantId);
    }

    /**
     * Dans le rayon, ou sans position du tout. Beaucoup de fiches (organisations, produits du noyau)
     * n'ont pas de coordonnées : les écarter vidait la recherche dès que l'utilisateur était localisé.
     * Le tri par distance les place après les fiches situées.
     */
    private static Query withinOrUnplaced(GeoPoint center, double radiusKm) {
        return Query.of(q -> q.bool(b -> b
                .should(within(center, radiusKm))
                .should(s -> s.bool(n -> n.mustNot(m -> m.exists(x -> x.field("location")))))
                .minimumShouldMatch("1")));
    }

    private static Query within(GeoPoint center, double radiusKm) {
        return Query.of(q -> q.geoDistance(gd -> gd
                .field("location")
                .distance(radiusKm + "km")
                .location(geoLocation(center))));
    }

    private static GeoLocation geoLocation(GeoPoint center) {
        return GeoLocation.of(g -> g.latlon(LatLonGeoLocation.of(ll ->
                ll.lat(center.latitude()).lon(center.longitude()))));
    }

    private static List<Float> toList(float[] vector) {
        List<Float> list = new ArrayList<>(vector.length);
        for (float value : vector) {
            list.add(value);
        }
        return list;
    }
}
