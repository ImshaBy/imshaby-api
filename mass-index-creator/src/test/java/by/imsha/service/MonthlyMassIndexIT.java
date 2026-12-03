package by.imsha.service;

import by.imsha.testing.mongo.MongoData;
import by.imsha.features.mass.index.MassIndexService;

import by.imsha.domain.mass.service.MassDomainService;

import by.imsha.Application;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.meilisearch.model.SearchResultItem;
import by.imsha.meilisearch.reader.DefaultMeilisearchReader;
import by.imsha.meilisearch.reader.MassSearchFilter;
import com.meilisearch.sdk.Client;
import com.meilisearch.sdk.Config;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Testcontainers
@SpringBootTest(classes = {Application.class, MonthlyMassIndexIT.FixedClockConfiguration.class})
@Execution(ExecutionMode.SAME_THREAD)
class MonthlyMassIndexIT {
    private static final String MEILI_KEY = "monthly-index-test-master-key";
    private static final String INDEX_UID = "monthly-mass-index";

    @Container
    static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:7.0").withExposedPorts(27017);
    @Container
    static final GenericContainer<?> MEILI = new GenericContainer<>("getmeili/meilisearch:v1.12.1")
            .withExposedPorts(7700).withEnv("MEILI_MASTER_KEY", MEILI_KEY);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017)
                + "/imshaby_monthly_index");
        registry.add("meilisearch.writer.host-url", MonthlyMassIndexIT::meiliUrl);
        registry.add("meilisearch.writer.api-key", () -> MEILI_KEY);
        registry.add("meilisearch.writer.index-uid", () -> INDEX_UID);
        registry.add("meilisearch.reader.host-url", MonthlyMassIndexIT::meiliUrl);
        registry.add("meilisearch.reader.api-key", () -> MEILI_KEY);
        registry.add("meilisearch.reader.index-uid", () -> INDEX_UID);
    }

    @Autowired MongoTemplate mongo;
    @Autowired MassIndexService indexService;
    @Autowired MassDomainService massDomainService;
    @Autowired ObjectMapper json;

    @TestBean(methodName = "isolatedCacheManager", enforceOverride = true)
    CacheManager cacheManager;

    @BeforeEach
    void isolate() {
        for (String collection : List.of("mass", "parish", "city")) {
            mongo.getCollection(collection).deleteMany(new Document());
        }
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    }

    static CacheManager isolatedCacheManager() {
        return new ConcurrentMapCacheManager();
    }

    @MongoData("mass-index/indexesMonthlyOccurrencesWithTheirDurationAndSkipsCancelledOccurrencesAndSeries/mongo.json")
    @Test
    void indexesMonthlyOccurrencesWithTheirDurationAndSkipsCancelledOccurrencesAndSeries() {
        indexService.updateIndex();

        var reader = new DefaultMeilisearchReader(new Client(new Config(meiliUrl(), MEILI_KEY)), INDEX_UID, json);
        var hits = reader.searchAllMasses(MassSearchFilter.builder()
                .cityId("monthly-city")
                .dateTimeFrom(OffsetDateTime.parse("2026-11-13T00:00:00+03:00"))
                .dateTimeTo(OffsetDateTime.parse("2026-11-21T23:59:59+03:00"))
                .build()).hits();
        assertThat(hits).extracting(SearchResultItem::massId, SearchResultItem::dateTime, SearchResultItem::duration)
                .containsExactly(tuple("active-series", LocalDateTime.of(2026, 11, 13, 11, 45), 2700));
    }

    @MongoData("mass-index/indexesWeeklySeriesAfterItsFirstCancellation/mongo.json")
    @Test
    void indexesWeeklySeriesAfterItsFirstCancellation() {
        massDomainService.cancelOccurrence("legacy-weekly", Instant.parse("2026-11-13T05:45:00Z"));
        var legacy = mongo.findById("legacy-weekly", Mass.class);
        assertThat(legacy.getCalendar().dtstart()).isEqualTo(Instant.parse("2026-11-13T05:45:00Z"));
        assertThat(legacy.getCalendar().exdates()).containsExactly(Instant.parse("2026-11-13T05:45:00Z"));
        indexService.updateIndex();

        var reader = new DefaultMeilisearchReader(new Client(new Config(meiliUrl(), MEILI_KEY)), INDEX_UID, json);
        var hits = reader.searchAllMasses(MassSearchFilter.builder()
                .cityId("legacy-city")
                .dateTimeFrom(OffsetDateTime.parse("2026-11-13T00:00:00+03:00"))
                .dateTimeTo(OffsetDateTime.parse("2026-11-21T23:59:59+03:00"))
                .build()).hits();
        assertThat(hits).extracting(SearchResultItem::massId, SearchResultItem::dateTime, SearchResultItem::duration)
                .containsExactlyInAnyOrder(tuple("legacy-weekly", LocalDateTime.of(2026, 11, 15, 8, 45), 3600),
                        tuple("legacy-weekly", LocalDateTime.of(2026, 11, 20, 8, 45), 3600));
    }

    private static String meiliUrl() {
        return "http://" + MEILI.getHost() + ":" + MEILI.getMappedPort(7700);
    }

    @TestConfiguration
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-11-14T09:00:00Z"), ZoneId.of("Europe/Minsk"));
        }
    }
}
