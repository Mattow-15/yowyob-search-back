package com.yowyob.search.infrastructure.config;

import com.yowyob.search.application.port.in.AnswerQuestions;
import com.yowyob.search.application.port.in.AuthenticateClient;
import com.yowyob.search.application.port.in.CrawlPlaces;
import com.yowyob.search.application.port.in.Geolocate;
import com.yowyob.search.application.port.in.HandleOrganizationEvent;
import com.yowyob.search.application.port.in.IndexDocuments;
import com.yowyob.search.application.port.in.SearchDocuments;
import com.yowyob.search.application.port.in.SyncOrganizations;
import com.yowyob.search.application.port.out.AddressGeocoder;
import com.yowyob.search.application.port.out.ClientRegistry;
import com.yowyob.search.application.port.out.DocumentSearch;
import com.yowyob.search.application.port.out.DocumentStore;
import com.yowyob.search.application.port.out.EmbeddingGenerator;
import com.yowyob.search.application.port.out.IpLocator;
import com.yowyob.search.application.port.out.LanguageModel;
import com.yowyob.search.application.port.out.OrganizationBranding;
import com.yowyob.search.application.port.out.OrganizationDirectory;
import com.yowyob.search.application.port.out.PlaceSource;
import com.yowyob.search.application.service.AnswerService;
import com.yowyob.search.application.service.ClientAuthenticationService;
import com.yowyob.search.application.service.CrawlService;
import com.yowyob.search.application.service.GeolocationService;
import com.yowyob.search.application.service.IndexingService;
import com.yowyob.search.application.service.OrganizationEventService;
import com.yowyob.search.application.service.OrganizationSyncService;
import com.yowyob.search.application.service.SearchService;
import com.yowyob.search.application.settings.CrawlSettings;
import com.yowyob.search.application.settings.GeoSettings;
import com.yowyob.search.domain.model.CrawlArea;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.service.KeywordParser;
import com.yowyob.search.infrastructure.adapter.in.kafka.KafkaProperties;
import com.yowyob.search.infrastructure.adapter.out.geo.GeoProperties;
import com.yowyob.search.infrastructure.adapter.out.kernel.KernelSyncProperties;
import com.yowyob.search.infrastructure.adapter.out.places.CrawlerProperties;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Assemble l'application : seul endroit où les services métier rencontrent Spring et les adaptateurs. */
@Configuration
@EnableConfigurationProperties({KernelAuthProperties.class, GeoProperties.class})
public class ApplicationConfig {

    @Bean
    GeoSettings geoSettings(GeoProperties properties) {
        return new GeoSettings(properties.enabled(),
                new GeoPoint(properties.defaultLat(), properties.defaultLon()), properties.defaultRadiusKm());
    }

    @Bean
    Geolocate geolocate(AddressGeocoder addressGeocoder, IpLocator ipLocator, GeoSettings settings) {
        return new GeolocationService(addressGeocoder, ipLocator, settings);
    }

    @Bean
    SearchDocuments searchDocuments(DocumentSearch documentSearch, EmbeddingGenerator embeddingGenerator,
            Geolocate geolocate, GeoSettings settings) {
        return new SearchService(documentSearch, embeddingGenerator, geolocate, new KeywordParser(), settings);
    }

    @Bean
    IndexDocuments indexDocuments(DocumentStore documentStore, EmbeddingGenerator embeddingGenerator) {
        return new IndexingService(documentStore, embeddingGenerator);
    }

    @Bean
    AnswerQuestions answerQuestions(SearchDocuments searchDocuments, LanguageModel languageModel) {
        return new AnswerService(searchDocuments, languageModel);
    }

    @Bean
    AuthenticateClient authenticateClient(ClientRegistry registry, KernelAuthProperties properties) {
        return new ClientAuthenticationService(registry, Duration.ofSeconds(properties.getCacheTtlSeconds()));
    }

    /** Import de lieux externes, seulement si {@code crawler.enabled=true}. */
    @Configuration
    @ConditionalOnProperty(prefix = "crawler", name = "enabled", havingValue = "true")
    @EnableConfigurationProperties(CrawlerProperties.class)
    static class CrawlerConfig {

        @Bean
        CrawlPlaces crawlPlaces(List<PlaceSource> sources, IndexDocuments indexDocuments,
                CrawlerProperties properties) {
            List<CrawlArea> areas = properties.cities().stream()
                    .map(city -> new CrawlArea(city.name(), city.lat(), city.lng(), city.radiusMeters()))
                    .toList();
            return new CrawlService(sources, indexDocuments, new CrawlSettings(properties.tenantId(),
                    properties.collection(), areas, properties.osmTypes()));
        }
    }

    /** Recopie des organisations du Kernel, seulement si {@code kernel.sync.enabled=true}. */
    @Configuration
    @ConditionalOnProperty(prefix = "kernel.sync", name = "enabled", havingValue = "true")
    @EnableConfigurationProperties(KernelSyncProperties.class)
    static class KernelSyncConfig {

        @Bean
        SyncOrganizations syncOrganizations(OrganizationDirectory directory, IndexDocuments indexDocuments,
                KernelSyncProperties properties) {
            return new OrganizationSyncService(directory, indexDocuments, properties.targetTenantId());
        }
    }

    /** Événements d'organisations du Kernel, seulement si {@code kafka.org.enabled=true}. */
    @Configuration
    @ConditionalOnProperty(prefix = "kafka.org", name = "enabled", havingValue = "true")
    @EnableConfigurationProperties(KafkaProperties.class)
    static class KafkaConfig {

        @Bean
        HandleOrganizationEvent handleOrganizationEvent(OrganizationBranding branding,
                IndexDocuments indexDocuments, KafkaProperties properties) {
            return new OrganizationEventService(branding, indexDocuments, properties.tenantId());
        }
    }
}
