package com.yowyob.search.infrastructure.adapter.in.web;

import com.yowyob.search.application.port.in.AnswerQuestions;
import com.yowyob.search.application.port.in.SearchDocuments;
import com.yowyob.search.domain.model.Answer;
import com.yowyob.search.domain.model.Faq;
import com.yowyob.search.domain.model.SearchDocument;
import com.yowyob.search.domain.model.SearchQuery;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Recherche générique. {@code GET /api/search?q=...} scopée au tenant ({@code X-Tenant-Id}),
 * filtrable par {@code collection}. Combine lexical + sémantique. La proximité géo s'active soit
 * explicitement ({@code lat}/{@code lon}/{@code radiusKm} ou {@code city}), soit via le langage
 * naturel (« près de moi » → géoloc de l'IP appelante).
 */
@RestController
public class SearchController {

    private final SearchDocuments searchDocuments;
    private final AnswerQuestions answerQuestions;

    public SearchController(SearchDocuments searchDocuments, AnswerQuestions answerQuestions) {
        this.searchDocuments = searchDocuments;
        this.answerQuestions = answerQuestions;
    }

    @GetMapping("/api/search/ai")
    public Mono<ResponseEntity<AiResult>> aiSearch(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestParam("q") String query,
            @RequestParam(value = "city", required = false) String city,
            ServerWebExchange exchange) {
        long startedAt = System.currentTimeMillis();
        return answerQuestions.answer(new SearchQuery(tenantId, query, null, 0, 10,
                        null, null, null, city, ClientIp.of(exchange)))
                .map(answer -> ResponseEntity.ok(AiResult.from(answer, startedAt)));
    }

    @GetMapping("/api/search/ai-mode")
    public Mono<ResponseEntity<AiResult>> aiMode(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestParam("q") String query,
            @RequestParam(value = "city", required = false) String city,
            ServerWebExchange exchange) {
        return aiSearch(tenantId, query, city, exchange);
    }

    @GetMapping("/api/search/faq")
    public Mono<ResponseEntity<Faq>> faq(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestParam("q") String query,
            @RequestParam(value = "city", required = false) String city,
            ServerWebExchange exchange) {
        return answerQuestions.faq(new SearchQuery(tenantId, query, null, 0, 8,
                        null, null, null, city, ClientIp.of(exchange)))
                .map(ResponseEntity::ok);
    }

    @GetMapping("/api/search/{externalId}/details")
    public Mono<ResponseEntity<Object>> details(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @PathVariable String externalId) {
        return searchDocuments.findByExternalId(tenantId, externalId)
                .map(doc -> ResponseEntity.ok((Object) (doc.source() != null ? doc.source() : Map.of())))
                .switchIfEmpty(Mono.just(ResponseEntity.notFound().build()));
    }

    /** Alias géo : le front envoie latitude/longitude/radius (km), on mappe vers /api/search. */
    @GetMapping("/api/search/near-me")
    public Mono<ResponseEntity<SearchResponse>> nearMe(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestParam(value = "q", defaultValue = "") String query,
            @RequestParam(value = "latitude") Double latitude,
            @RequestParam(value = "longitude") Double longitude,
            @RequestParam(value = "radius", defaultValue = "10") Double radius,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            ServerWebExchange exchange) {
        SearchQuery request = new SearchQuery(tenantId, query, null, page, size,
                latitude, longitude, radius, null, ClientIp.of(exchange));
        return searchDocuments.search(request)
                .map(SearchController::toHit)
                .collectList()
                .map(hits -> ResponseEntity.ok(new SearchResponse(hits.size(), hits)));
    }

    /** Liste paginée des documents, sans mot-clé : alimente le sitemap du front. */
    @GetMapping("/api/search/documents")
    public Mono<ResponseEntity<DocumentsResponse>> documents(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "100") int size) {
        return searchDocuments.list(tenantId, page, size)
                .map(result -> ResponseEntity.ok(new DocumentsResponse(result.total(),
                        result.documents().stream()
                                .map(doc -> new DocumentSummary(doc.collection(), doc.externalId(), doc.title()))
                                .toList())));
    }

    /** Autocomplétion : retourne les titres qui préfixent la saisie (edge-ngram). */
    @GetMapping("/api/search/autocomplete")
    public Mono<ResponseEntity<List<String>>> autocomplete(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestParam("q") String query,
            @RequestParam(value = "size", defaultValue = "8") int size) {
        return searchDocuments.suggest(tenantId, query, size)
                .collectList()
                .map(ResponseEntity::ok);
    }

    @GetMapping("/api/search")
    public Mono<ResponseEntity<SearchResponse>> search(
            @RequestHeader("X-Tenant-Id") String tenantId,
            @RequestParam("q") String query,
            @RequestParam(value = "collection", required = false) String collection,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestParam(value = "lat", required = false) Double lat,
            @RequestParam(value = "lon", required = false) Double lon,
            @RequestParam(value = "radiusKm", required = false) Double radiusKm,
            @RequestParam(value = "city", required = false) String city,
            ServerWebExchange exchange) {
        SearchQuery request = new SearchQuery(tenantId, query, collection, page, size, lat, lon, radiusKm, city,
                ClientIp.of(exchange));
        return searchDocuments.search(request)
                .map(SearchController::toHit)
                .collectList()
                .map(hits -> ResponseEntity.ok(new SearchResponse(hits.size(), hits)));
    }

    private static SearchHit toHit(SearchDocument doc) {
        Double lat = doc.location() != null ? doc.location().latitude() : null;
        Double lon = doc.location() != null ? doc.location().longitude() : null;
        return new SearchHit(doc.collection(), doc.externalId(), doc.title(), lat, lon, doc.source());
    }

    public record SearchHit(String collection, String id, String title, Double latitude, Double longitude,
            Map<String, Object> source) {
    }

    public record DocumentSummary(String collection, String id, String title) {
    }

    public record DocumentsResponse(long total, List<DocumentSummary> results) {
    }

    public record SearchResponse(int count, List<SearchHit> results) {
    }

    public record AiResult(String aiAnswer, String intent, String rewrittenQuery,
            List<Map<String, Object>> sources, List<String> subQueries,
            long processingTimeMs, boolean aiMode) {

        static AiResult from(Answer answer, long startedAt) {
            return new AiResult(answer.text(), "GENERAL", answer.query(),
                    answer.sources().stream().map(AiResult::toSource).toList(), List.of(),
                    System.currentTimeMillis() - startedAt, true);
        }

        private static Map<String, Object> toSource(SearchDocument doc) {
            Map<String, Object> source = new LinkedHashMap<>(doc.source());
            source.put("id", doc.externalId());
            source.put("title", doc.title());
            source.put("collection", doc.collection());
            if (doc.location() != null) {
                source.put("latitude", doc.location().latitude());
                source.put("longitude", doc.location().longitude());
            }
            return source;
        }
    }
}
