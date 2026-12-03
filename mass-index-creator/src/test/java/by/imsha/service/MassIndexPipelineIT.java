package by.imsha.service;

import by.imsha.Application;
import by.imsha.features.mass.index.MassIndexService;
import by.imsha.meilisearch.reader.DefaultMeilisearchReader;
import by.imsha.meilisearch.reader.MassSearchFilter;
import by.imsha.testing.mongo.MongoData;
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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(classes = {Application.class, MassIndexPipelineIT.FixedClockConfiguration.class})
@Execution(ExecutionMode.SAME_THREAD)
class MassIndexPipelineIT {
    private static final String MEILI_KEY = "pipeline-test-master-key";
    @Container static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:7.0").withExposedPorts(27017);
    @Container static final GenericContainer<?> MEILI = new GenericContainer<>("getmeili/meilisearch:v1.12.1")
            .withExposedPorts(7700).withEnv("MEILI_MASTER_KEY", MEILI_KEY);

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017) + "/imshaby_index_pipeline");
        registry.add("meilisearch.writer.host-url", () -> "http://" + MEILI.getHost() + ":" + MEILI.getMappedPort(7700));
        registry.add("meilisearch.writer.api-key", () -> MEILI_KEY);
        registry.add("meilisearch.writer.index-uid", () -> "mass-index-pipeline");
        registry.add("meilisearch.reader.host-url", () -> "http://" + MEILI.getHost() + ":" + MEILI.getMappedPort(7700));
        registry.add("meilisearch.reader.api-key", () -> MEILI_KEY);
        registry.add("meilisearch.reader.index-uid", () -> "mass-index-pipeline");
    }

    @Autowired MongoTemplate mongo;
    @Autowired CacheManager cacheManager;
    @Autowired MassIndexService indexService;
    @Autowired ObjectMapper json;

    @BeforeEach
    void isolate() {
        for (String collection : List.of("mass", "parish", "city")) {
            mongo.getCollection(collection).deleteMany(new Document());
        }
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    }

    @MongoData("mass-index/indexesOnlyApprovedMassAndReaderFindsIt/mongo.json")
    @Test void indexesOnlyApprovedMassAndReaderFindsIt() {
        LocalDate today = LocalDate.of(2026, 11, 14);
        LocalTime calendarTime = LocalTime.of(11, 45);

        indexService.updateIndex();

        var reader = new DefaultMeilisearchReader(new Client(new Config(
                "http://" + MEILI.getHost() + ":" + MEILI.getMappedPort(7700), MEILI_KEY)),
                "mass-index-pipeline", json);
        var hits = reader.searchAllMasses(MassSearchFilter.builder()
                .cityId("pipeline-city")
                .dateTimeFrom(today.minusDays(1).atStartOfDay().atOffset(ZoneOffset.ofHours(3)))
                .dateTimeTo(today.plusDays(7).atTime(LocalTime.MAX).atOffset(ZoneOffset.ofHours(3)))
                .build()).hits();
        assertThat(hits).extracting(item -> item.massId()).containsExactly("pipeline-mass", "pipeline-mass");
        assertThat(hits).extracting(item -> item.dateTime())
                .containsExactlyInAnyOrder(today.atTime(calendarTime), today.plusDays(7).atTime(calendarTime));
        assertThat(hits).extracting(item -> item.parish().id()).contains("pipeline-parish")
                .doesNotContain("pipeline-pending-parish");
        assertThat(hits).extracting(item -> item.parish().state()).containsOnly("APPROVED");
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
