package by.imsha.rest;

import by.imsha.testing.mongo.MongoData;
import by.imsha.Application;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.utils.DateTimeProvider;
import by.imsha.infrastructure.persistence.mass.repository.MassRepository;
import by.imsha.infrastructure.persistence.parish.repository.ParishRepository;
import by.imsha.infrastructure.persistence.city.repository.CityRepository;
import by.imsha.meilisearch.reader.MeilisearchReader;
import by.imsha.meilisearch.reader.SearchResult;
import by.imsha.meilisearch.reader.MassSearchFilter;
import by.imsha.meilisearch.model.SearchResultItem;
import by.imsha.meilisearch.model.Geo;
import org.bson.Document;
import org.bson.types.ObjectId;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.cache.CacheManager;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import jakarta.servlet.http.Cookie;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(classes = Application.class)
@org.springframework.context.annotation.Import(FixedClockTestConfiguration.class)
@AutoConfigureMockMvc
@ActiveProfiles({"test", "qa"})
@Execution(ExecutionMode.SAME_THREAD)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MassControllerMockMvcIT {
    private static final String URL = "/api/mass";
    private static final String KEY = "TEST_API_KEY";
    @Container static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:7.0").withExposedPorts(27017);
    static final WireMockServer IDENTITY = new WireMockServer(WireMockConfiguration.options().dynamicPort());
    static { IDENTITY.start(); }
    @AfterAll static void stopStub() { IDENTITY.stop(); }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017) + "/imshaby_mass_mockmvc");
        registry.add("fusionauth.url", IDENTITY::baseUrl);
        registry.add("fusionauthPublic.url", IDENTITY::baseUrl);
    }
    @Autowired MockMvc mvc;
    @MockitoSpyBean DateTimeProvider dateTimeProvider;
    @Autowired MassRepository masses;
    @Autowired MongoTemplate mongo;
    @Autowired ParishRepository parishes;
    @Autowired CityRepository cities;
    @Autowired CacheManager caches;
    @Autowired ObjectMapper json;
    private V1TestApi api;
    @MockitoBean MeilisearchReader meilisearchReader;
    private String directory;
    @BeforeEach void isolate(TestInfo info) {
        directory = "mass-mockmvc/" + info.getTestMethod().orElseThrow().getName() + "/";
        api = new V1TestApi(mvc, json);
        masses.deleteAll();
        parishes.deleteAll();
        cities.deleteAll();
        caches.getCacheNames().forEach(name -> caches.getCache(name).clear());
        IDENTITY.resetAll();
        when(dateTimeProvider.nowSystemDefaultZone()).thenReturn(LocalDateTime.now().withNano(0));
    }
    private String fixture(String name) throws Exception {
        return new ClassPathResource(directory + name).getContentAsString(StandardCharsets.UTF_8);
    }
    private Document storedMass(String id) {
        return mongo.getCollection(mongo.getCollectionName(Mass.class))
                .find(new Document("_id", new ObjectId(id))).first();
    }

    private void assertCalendar(String id, Instant dtstart, String rrule) {
        assertThat(storedMass(id).get("calendar", Document.class))
                .containsEntry("dtstart", java.util.Date.from(dtstart))
                .containsEntry("timezone", "Europe/Minsk")
                .containsEntry("rrule", rrule);
    }

    private void assertReadMatchesCreation(String id, JsonNode created) throws Exception {
        MvcResult result = mvc.perform(get(URL + "/" + id).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(created);
    }
    private SearchResultItem indexedMass(String cityId, String parishId) {
        return new SearchResultItem("record-1", "mass-1", 60,
                LocalDateTime.of(2024, 6, 24, 8, 0),
                new by.imsha.meilisearch.model.Parish(parishId, true, "APPROVED"),
                "Morning mass", "be", false, false,
                new by.imsha.meilisearch.model.City(cityId), null,
                new Geo(53.9, 27.57), 120L);
    }
    private void assertJson(MvcResult result, String id) throws Exception {
        assertThat(result.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", id)));
    }
    private String parishConfirmation(String parishId) throws Exception {
        return api.getEntity(V1TestApi.PARISHES, parishId).path("lastConfirmRelevance").asText();
    }

    private String checkedModified(JsonNode node) {
        String value = node.path("lastModifiedDate").asText();
        assertThat(value).isNotBlank();
        assertThat(LocalDateTime.parse(value, DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"))).isNotNull();
        return value;
    }
    private void assertValidationError(MvcResult result, String code, String field) throws Exception {
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.path("errors").size()).isEqualTo(1);
        assertThat(body.path("errors").get(0).path("code").asText()).isEqualTo(code);
        assertThat(body.path("errors").get(0).path("field").asText()).isEqualTo(field);
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${timestamp}", body.path("timestamp").asText())));
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @Test void createPeriodicMass() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        String id = body.path("id").asText();
        assertThat(id).matches("[0-9a-f]{24}");
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${id}", id)
                .replace("${lastModifiedDate}", checkedModified(body))));
        assertThat(api.getEntity(V1TestApi.MASSES, id).path("days")).isEqualTo(json.readTree("[1]"));
        assertCalendar(id, Instant.parse("2025-01-06T05:00:00Z"), "FREQ=WEEKLY;BYDAY=MO");
        assertReadMatchesCreation(id, body);
    }


    @Test void createMovesExplicitLowerBoundToFirstSelectedWeekday() throws Exception {
        JsonNode created = createFromFixture("createMovesExplicitLowerBoundToFirstSelectedWeekday");
        String id = created.path("id").asText();
        assertThat(created.path("startDate").asText()).isEqualTo("01/13/2025");
        assertThat(created.path("endDate").asText()).isEqualTo("01/14/2025");
        assertThat(created.path("days")).isEqualTo(json.readTree("[2,1]"));
        assertCalendar(id, Instant.parse("2025-01-13T05:00:00Z"), "FREQ=WEEKLY;BYDAY=TU,MO;UNTIL=20250114T050000Z");
        assertReadMatchesCreation(id, created);
    }

    @Test void createWithoutStartDateUsesMinskTodayInclusively() throws Exception {
        when(dateTimeProvider.nowZoned()).thenReturn(Instant.parse("2023-07-15T23:15:00Z").atZone(ZoneId.of("UTC")));
        JsonNode created = createFromFixture("createWithoutStartDateUsesMinskTodayInclusively");
        String id = created.path("id").asText();
        assertThat(created.path("startDate").asText()).isEqualTo("07/16/2023");
        assertThat(created.path("time").asText()).isEqualTo("00:30");
        assertCalendar(id, Instant.parse("2023-07-15T21:30:00Z"), "FREQ=WEEKLY;BYDAY=SU");
        assertReadMatchesCreation(id, created);
    }

    @Test void createWithoutStartDateRejectsRangeWithoutOccurrences() throws Exception {
        assertCreateRejected("createWithoutStartDateRejectsRangeWithoutOccurrences", "request.json", "days", "MASS.002");
        assertCreateRejected("createWithoutStartDateRejectsRangeWithoutOccurrences", "expired-request.json", "startDate", "MASS.001");
        assertCreateRejected("createWithoutStartDateRejectsRangeWithoutOccurrences", "some-days-outside-request.json", "days", "MASS.002");
    }

    @Test void createRejectsWeekdayZero() throws Exception {
        assertCreateRejected("createRejectsWeekdayZero", "request.json", "days", "MASS.002");
    }

    private void assertCreateRejected(String scenario, String fixture, String field, String code) throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleFixture(scenario, fixture)))
                .andExpect(status().isBadRequest()).andReturn();
        JsonNode errors = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("errors");
        assertThat(errors.size()).isEqualTo(1);
        assertThat(errors.get(0).path("field").asText()).isEqualTo(field);
        assertThat(errors.get(0).path("code").asText()).isEqualTo(code);
        assertThat(masses.count()).isZero();
    }

    private JsonNode createFromFixture(String scenario) throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(scheduleFixture(scenario, "request.json")))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String scheduleFixture(String scenario, String file) throws Exception {
        return new ClassPathResource("feature/mass/schedule/v1/" + scenario + "/" + file)
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @Test void createAcceptsStartDateOnAnySelectedWeekday() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isCreated()).andReturn();
        JsonNode created = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String id = created.path("id").asText();
        assertThat(id).matches("[0-9a-f]{24}");
        assertThat(created.path("startDate").asText()).isEqualTo("01/08/2025");
        assertThat(created.path("days")).isEqualTo(json.readTree("[1,3]"));
        assertThat(api.getEntity(URL, id)).isEqualTo(created);
    }

    @MongoData("feature/mass/schedule/v1/replaceWithoutStartDateRetainsMigratedSeriesLowerBound/mongo.json")
    @Test void replaceWithoutStartDateRetainsMigratedSeriesLowerBound() throws Exception {
        when(dateTimeProvider.nowZoned()).thenReturn(Instant.parse("2026-04-03T12:00:00Z").atZone(ZoneId.of("UTC")));
        String id = "000000000000000000000001";
        var scenario = "replaceWithoutStartDateRetainsMigratedSeriesLowerBound";
        assertThat(api.getEntity(URL, id).path("startDate").asText()).isEqualTo("01/06/2025");
        mvc.perform(put(URL + "/" + id).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(scheduleFixture(scenario, "request.json")))
                .andExpect(status().isOk());
        var updated = api.getEntity(URL, id);
        assertThat(updated.path("startDate").asText()).isEqualTo("01/08/2025");
        assertThat(updated.path("endDate").asText()).isEqualTo("01/08/2025");
        assertThat(updated.path("days")).isEqualTo(json.readTree("[3]"));
        assertCalendar(id, Instant.parse("2025-01-08T06:00:00Z"), "FREQ=WEEKLY;BYDAY=WE;UNTIL=20250108T060000Z");
    }

    @MongoData("feature/mass/schedule/v1/replaceWithoutStartDateRetainsMigratedSeriesLowerBound/mongo.json")
    @Test void replaceWithDisplayedStartDateMovesToNewWeekday() throws Exception {
        String id = "000000000000000000000001";
        var scenario = "replaceWithDisplayedStartDateMovesToNewWeekday";
        var before = api.getEntity(URL, id);
        assertThat(before.path("startDate").asText()).isEqualTo("01/06/2025");
        mvc.perform(put(URL + "/" + id).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(scheduleFixture(scenario, "request.json")))
                .andExpect(status().isOk());
        assertThat(api.getEntity(URL, id).path("startDate").asText()).isEqualTo("01/10/2025");
        assertCalendar(id, Instant.parse("2025-01-10T05:00:00Z"), "FREQ=WEEKLY;BYDAY=FR");
    }

    @MongoData("mass-mockmvc/storedSingleRuleUsesItsTimestampAcrossTheLocalDateBoundary/mongo.json")
    @Test void replaceWithoutPreviousSeriesStartUsesMinskToday() throws Exception {
        String id = "000000000000000000000001";
        assertThat(api.getEntity(URL, id).path("startDate").isNull()).isTrue();
        mvc.perform(put(URL + "/" + id).header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleFixture("replaceWithoutPreviousSeriesStartUsesMinskToday", "request.json")))
                .andExpect(status().isOk());
        assertThat(api.getEntity(URL, id).path("startDate").asText()).isEqualTo("07/17/2023");
        assertCalendar(id, Instant.parse("2023-07-17T05:00:00Z"), "FREQ=WEEKLY;BYDAY=MO");
    }

    @MongoData("mass-mockmvc/replaceAcceptsAlignedStartDate/mongo.json")
    @Test void replaceAcceptsAlignedStartDate() throws Exception {
        String id = "000000000000000000000001";
        replaceOrRefreshWithAlignedStart(URL + "/" + id, id);
    }

    @MongoData("mass-mockmvc/refreshAcceptsAlignedStartDateAndNewWeekdaysTogether/mongo.json")
    @Test void refreshAcceptsAlignedStartDateAndNewWeekdaysTogether() throws Exception {
        String id = "000000000000000000000001";
        replaceOrRefreshWithAlignedStart(URL + "/refresh/" + id, id);
    }

    @MongoData("feature/mass/schedule/v1/replaceWithoutStartDateRetainsMigratedSeriesLowerBound/mongo.json")
    @Test void refreshMovesExplicitLowerBoundToFirstSelectedWeekday() throws Exception {
        String id = "000000000000000000000001";
        String path = URL + "/refresh/" + id;
        mvc.perform(put(path).header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleFixture("refreshMovesExplicitLowerBoundToFirstSelectedWeekday", "request.json")))
                .andExpect(status().isOk());
        assertThat(api.getEntity(URL, id).path("startDate").asText()).isEqualTo("01/13/2025");
        assertCalendar(id, Instant.parse("2025-01-13T05:00:00Z"), "FREQ=WEEKLY;BYDAY=MO");
    }

    @MongoData("feature/mass/schedule/v1/replaceWithoutStartDateRetainsMigratedSeriesLowerBound/mongo.json")
    @Test void refreshMovesExistingLowerBoundToFirstNewWeekday() throws Exception {
        String id = "000000000000000000000001";
        String path = URL + "/refresh/" + id;
        mvc.perform(put(path).header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleFixture("refreshMovesExistingLowerBoundToFirstNewWeekday", "request.json")))
                .andExpect(status().isOk());
        assertThat(api.getEntity(URL, id).path("startDate").asText()).isEqualTo("01/08/2025");
        assertCalendar(id, Instant.parse("2025-01-08T06:00:00Z"), "FREQ=WEEKLY;BYDAY=FR,WE");
    }

    private void replaceOrRefreshWithAlignedStart(String path, String id) throws Exception {
        assertJson(mvc.perform(put(path).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isOk()).andReturn(), id);
        JsonNode updated = api.getEntity(URL, id);
        assertThat(updated.path("startDate").asText()).isEqualTo("01/08/2025");
        assertThat(updated.path("days")).isEqualTo(json.readTree("[1,3]"));
        assertThat(updated.path("time").asText()).isEqualTo("09:00");
    }

    @Test void createBoundedWeeklyMassKeepsOriginalDatesAndDayOrder() throws Exception {
        String request = new ClassPathResource(
                "feature/mass/schedule/v1/createBoundedWeeklyMassKeepsOriginalDatesAndDayOrder/request.json")
                .getContentAsString(StandardCharsets.UTF_8);
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String id = body.path("id").asText();

        assertThat(body.path("startDate").asText()).isEqualTo("01/03/2025");
        assertThat(body.path("endDate").asText()).isEqualTo("01/10/2025");
        Mass stored = masses.findById(id).orElseThrow();
        assertThat(stored.getDuration()).isEqualTo(2700L);
        assertCalendar(id, Instant.parse("2025-01-03T05:00:00Z"),
                "FREQ=WEEKLY;BYDAY=FR,MO;UNTIL=20250110T050000Z");
        assertReadMatchesCreation(id, body);
    }

    @MongoData("mass-mockmvc/storedRuleControlsV1AndWeeklyCalendar/mongo.json")
    @Test void storedRuleControlsV1AndWeeklyCalendar() throws Exception {
        String parishId = "000000000000000000000001";
        String massId = "000000000000000000000001";

        JsonNode detail = json.readTree(mvc.perform(get(URL + "/" + massId).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(detail.path("time").asText()).isEqualTo("11:30");
        assertThat(detail.path("days")).isEqualTo(json.readTree("[5,3]"));
        assertThat(detail.path("startDate").asText()).isEqualTo("06/26/2024");
        assertThat(detail.path("endDate").asText()).isEqualTo("06/28/2024");
        JsonNode filtered = json.readTree(mvc.perform(get(URL).header("X-Api-Key", KEY)
                        .param("filter", "parishId==" + parishId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(filtered.size()).isEqualTo(1);
        assertThat(filtered.get(0)).isEqualTo(detail);

        JsonNode week = weekForParish(parishId, "24-06-2024");
        assertThat(week.size()).isEqualTo(2);
        assertThat(week.get(0).path("date").asText()).isEqualTo("06/26/2024");
        assertThat(week.get(1).path("date").asText()).isEqualTo("06/28/2024");
        for (JsonNode day : week) {
            JsonNode hours = day.path("massHours");
            assertThat(hours.size()).isEqualTo(1);
            assertThat(hours.get(0).path("hour").asText()).isEqualTo("11:30");
            assertThat(hours.get(0).path("data").get(0).path("id").asText()).isEqualTo(massId);
        }
        assertThat(weekForParish(parishId, "17-06-2024").isEmpty()).isTrue();
        assertThat(weekForParish(parishId, "01-07-2024").isEmpty()).isTrue();
    }

    @MongoData("mass-mockmvc/storedSingleRuleUsesItsTimestampAcrossTheLocalDateBoundary/mongo.json")
    @Test void storedSingleRuleUsesItsTimestampAcrossTheLocalDateBoundary() throws Exception {
        String parishId = "000000000000000000000001";
        String massId = "000000000000000000000001";

        JsonNode detail = json.readTree(mvc.perform(get(URL + "/" + massId).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(detail.path("singleStartTimestamp").asLong())
                .isEqualTo(java.time.Instant.parse("2024-06-24T22:30:00Z").getEpochSecond());
        assertThat(detail.path("periodic").asBoolean()).isFalse();
        assertThat(detail.path("time").isNull()).isTrue();
        JsonNode week = weekForParish(parishId, "24-06-2024");
        assertThat(week.size()).isEqualTo(1);
        assertThat(week.get(0).path("date").asText()).isEqualTo("06/25/2024");
        assertThat(week.get(0).path("massHours").get(0).path("hour").asText()).isEqualTo("01:30");
    }

    private JsonNode weekForParish(String parishId, String date) throws Exception {
        MvcResult result = mvc.perform(get(URL + "/week").param("parishId", parishId).param("date", date))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).path("schedule");
    }

    @MongoData("feature/mass/schedule/v1/weekDisplaysZonedOccurrencesInMinsk/mongo.json")
    @Test void weekDisplaysZonedOccurrencesInMinsk() throws Exception {
        String parishId = "000000000000000000000001";
        JsonNode march22 = weekForParish(parishId, "16-03-2026");
        assertThat(march22.size()).isEqualTo(1);
        assertThat(march22.get(0).path("date").asText()).isEqualTo("03/22/2026");
        assertThat(march22.get(0).path("massHours").get(0).path("hour").asText()).isEqualTo("10:00");

        JsonNode march29 = weekForParish(parishId, "23-03-2026");
        assertThat(march29.size()).isEqualTo(1);
        assertThat(march29.get(0).path("date").asText()).isEqualTo("03/29/2026");
        assertThat(march29.get(0).path("massHours").get(0).path("hour").asText()).isEqualTo("09:00");
    }

    @Test void missingCityIsRejectedWithoutWrite() throws Exception {
        mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @MongoData("mass-mockmvc/getExistingAndMissingMass/mongo.json")
    @Test void getExistingAndMissingMass() throws Exception {
        String mass = "000000000000000000000001";
        assertThat(storedMass(mass)).containsKey("calendar");
        JsonNode body = json.readTree(mvc.perform(get(URL + "/" + mass).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(body.path("id").asText()).isEqualTo(mass);
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${id}", mass)
                .replace("${lastModifiedDate}", checkedModified(body))));
        mvc.perform(get(URL + "/000000000000000000000000").header("X-Api-Key", KEY))
                .andExpect(status().isNotFound());
    }

    @MongoData("mass-mockmvc/replaceMassUpdatesStoredTime/mongo.json")
    @Test void replaceMassUpdatesStoredTime() throws Exception {
        String mass = "000000000000000000000001";
        assertJson(mvc.perform(put(URL + "/" + mass).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isOk()).andReturn(), mass);
        assertThat(api.getEntity(V1TestApi.MASSES, mass).path("time").asText()).isEqualTo("09:00");
        assertCalendar(mass, Instant.parse("2025-01-06T06:00:00Z"), "FREQ=WEEKLY;BYDAY=MO");
    }

    @MongoData("mass-mockmvc/refreshMassChangesOnlyProvidedField/mongo.json")
    @Test void refreshMassChangesOnlyProvidedField() throws Exception {
        String mass = "000000000000000000000001";
        assertJson(mvc.perform(put(URL + "/refresh/" + mass).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isOk()).andReturn(), mass);
        JsonNode updated = api.getEntity(V1TestApi.MASSES, mass);
        assertThat(updated.path("time").asText()).isEqualTo("09:00");
        assertThat(updated.path("cityId").asText()).isEqualTo("city-1");
        assertThat(updated.path("parishId").asText()).isEqualTo("parish-1");
        assertCalendar(mass, Instant.parse("2025-01-06T06:00:00Z"), "FREQ=WEEKLY;BYDAY=MO");
    }

    @MongoData("mass-mockmvc/deleteMassRemovesIt/mongo.json")
    @Test void deleteMassRemovesIt() throws Exception {
        String mass = "000000000000000000000001";
        assertJson(mvc.perform(delete(URL + "/" + mass).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn(), mass);
        api.expectMissing(V1TestApi.MASSES, mass);
    }

    @Test void missingMassCannotBeUpdatedOrDeleted() throws Exception {
        String id = "000000000000000000000000";
        mvc.perform(put(URL + "/" + id).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isNotFound());
        mvc.perform(delete(URL + "/" + id).header("X-Api-Key", KEY))
                .andExpect(status().isNotFound());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @MongoData("mass-mockmvc/invalidRemovalIntervalPreservesMass/mongo.json")
    @Test void invalidRemovalIntervalPreservesMass() throws Exception {
        String mass = "000000000000000000000001";
        mvc.perform(delete(URL + "/" + mass).param("from", "02-01-2025")
                        .param("to", "01-01-2025").header("X-Api-Key", KEY))
                .andExpect(status().isBadRequest());
        api.getEntity(V1TestApi.MASSES, mass);
    }

    @MongoData("mass-mockmvc/removalFromDateWithoutToTruncatesPeriodicMass/mongo.json")
    @Test void removalFromDateWithoutToTruncatesPeriodicMass() throws Exception {
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(delete(URL + "/" + mass).param("from", "08-01-2025")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", mass)));
        JsonNode remaining = api.getEntity(V1TestApi.MASSES, mass);
        assertThat(remaining.path("startDate").asText()).isEqualTo("01/06/2025");
        assertThat(remaining.path("endDate").asText()).isEqualTo("01/07/2025");
        assertThat(remaining.path("days")).isEqualTo(json.readTree("[1]"));
        assertThat(api.filtered(V1TestApi.MASSES).size()).isEqualTo(1);
    }

    @MongoData("mass-mockmvc/removeAllMassesByParish/mongo.json")
    @Test void removeAllMassesByParish() throws Exception {
        String parish = "000000000000000000000001";
        String first = "000000000000000000000001";
        MvcResult result = mvc.perform(delete(URL).param("parishId", parish)
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        assertThat(body.path("status").asText()).isEqualTo("DELETED");
        assertThat(body.path("entities").get(0).asText()).isEqualTo(first);
        api.expectMissing(V1TestApi.MASSES, first);
        assertThat(storedMass(first)).isNull();
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @MongoData("mass-mockmvc/cachedMassReadAfterBulkDeleteReturnsNotFound/mongo.json")
    @Test void cachedMassReadAfterBulkDeleteReturnsNotFound() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        JsonNode first = json.readTree(mvc.perform(get(URL + "/" + mass).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(first.path("id").asText()).isEqualTo(mass);
        JsonNode expected = json.readTree(fixture("response.json")
                .replace("${id}", mass)
                .replace("${parishId}", parish)
                .replace("${lastModifiedDate}", checkedModified(first)));
        assertThat(first).isEqualTo(expected);
        MvcResult deletion = mvc.perform(delete(URL).param("parishId", parish)
                .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(deletion.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("entities").get(0).asText()).isEqualTo(mass);
        api.expectMissing(V1TestApi.MASSES, mass);
        assertThat(storedMass(mass)).isNull();
    }

    @Test void anonymousCannotCreateMass() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isUnauthorized());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @MongoData("mass-mockmvc/anonymousCannotDeleteMass/mongo.json")
    @Test void anonymousCannotDeleteMass() throws Exception {
        String mass = "000000000000000000000001";
        mvc.perform(delete(URL + "/" + mass)).andExpect(status().isUnauthorized());
        api.getEntity(V1TestApi.MASSES, mass);
    }

    @Test void createSingleMassUsesTimestamp() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String id = body.path("id").asText();
        assertThat(id).matches("[0-9a-f]{24}");
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${id}", id).replace("${lastModifiedDate}", checkedModified(body))));
        JsonNode stored = api.getEntity(V1TestApi.MASSES, id);
        assertThat(stored.path("singleStartTimestamp").asLong()).isEqualTo(1_700_000_000L);
        assertThat(stored.path("time")).isEqualTo(json.nullNode());
        assertCalendar(id, Instant.parse("2023-11-14T22:13:20Z"), "FREQ=DAILY;UNTIL=20231114T221320Z");
        assertReadMatchesCreation(id, body);
    }

    @Test void singleMassAcceptsStartDateWithoutWeekdays() throws Exception {
        MvcResult creation = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isCreated()).andReturn();
        String id = json.readTree(creation.getResponse().getContentAsString()).path("id").asText();
        assertThat(id).matches("[0-9a-f]{24}");
        JsonNode single = api.getEntity(URL, id);
        assertThat(single.path("periodic").asBoolean()).isFalse();
        assertThat(single.path("singleStartTimestamp").asLong()).isEqualTo(1_700_000_000L);
        assertThat(single.path("startDate").isNull()).isTrue();
        assertThat(single.path("days").isNull()).isTrue();
    }

    @Test void singleMassRejectsTime() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest()).andReturn();
        assertValidationError(result, "MASS.007", "time");
    }

    @Test void singleMassRejectsNonEmptyDays() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest()).andReturn();
        assertValidationError(result, "MASS.009", "days");
    }

    @Test void periodicMassRejectsEmptyDays() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest()).andReturn();
        assertValidationError(result, "MASS.008", "days");
    }

    @Test void periodicMassRejectsDuplicateDays() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest()).andReturn();
        assertValidationError(result, "MASS.002", "days");
    }

    @Test void periodicMassRejectsDayOutsideShortDateRange() throws Exception {
        MvcResult result = mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest()).andReturn();
        assertValidationError(result, "MASS.002", "days");
    }

    @Test void missingParishIsRejected() throws Exception {
        mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @Test void invalidPeriodicTimeIsRejected() throws Exception {
        mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @Test void missingPeriodicDaysAreRejected() throws Exception {
        mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @Test void refreshMissingMassReturns404() throws Exception {
        mvc.perform(put(URL + "/refresh/000000000000000000000000")
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("request.json")))
                .andExpect(status().isNotFound());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @MongoData("mass-mockmvc/refreshWithoutBodyKeepsMass/mongo.json")
    @Test void refreshWithoutBodyKeepsMass() throws Exception {
        String mass = "000000000000000000000001";
        mvc.perform(put(URL + "/refresh/" + mass).header("X-Api-Key", KEY))
                .andExpect(status().isOk());
        JsonNode updated = api.getEntity(V1TestApi.MASSES, mass);
        assertThat(updated.path("time").asText()).isEqualTo("08:00");
        assertThat(updated.path("days")).isEqualTo(json.readTree("[1]"));
    }

    @MongoData("mass-mockmvc/bulkRefreshUpdatesParishTimestamp/mongo.json")
    @Test void bulkRefreshUpdatesParishTimestamp() throws Exception {
        String parish = "000000000000000000000001";
        when(dateTimeProvider.nowSystemDefaultZone()).thenReturn(LocalDateTime.ofInstant(Instant.parse("2023-07-17T07:00:00Z"), ZoneId.systemDefault()));
        MvcResult result = mvc.perform(put(URL).param("parishId", parish)
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        assertThat(body.path("entities").get(0).asText()).isEqualTo(parish);
        assertThat(body.path("status").asText()).isEqualTo("UPDATED");
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("lastConfirmRelevance").asText()).isEqualTo("17-07-2023 10:00:00");
    }

    @Test void bulkDeleteRejectsUnknownParish() throws Exception {
        mvc.perform(delete(URL).param("parishId", "000000000000000000000000")
                        .header("X-Api-Key", KEY)).andExpect(status().isNotFound());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @MongoData("mass-mockmvc/deleteWholePeriodicMassThroughInterval/mongo.json")
    @Test void deleteWholePeriodicMassThroughInterval() throws Exception {
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(delete(URL + "/" + mass)
                        .param("from", "31-12-2024").param("to", "01-02-2025")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        assertThat(body.size()).isEqualTo(1);
        assertThat(body.get(0).path("status").asText()).isEqualTo("DELETED");
        assertThat(body.get(0).path("id").asText()).isEqualTo(mass);
        api.expectMissing(V1TestApi.MASSES, mass);
    }

    @MongoData("mass-mockmvc/removeMiddleOfPeriodicMassSplitsStoredRange/mongo.json")
    @Test void removeMiddleOfPeriodicMassSplitsStoredRange() throws Exception {
        String original = "000000000000000000000001";
        assertThat(api.getEntity(URL, original).path("endDate").asText()).isEqualTo("01/31/2025");
        mvc.perform(put(URL + "/refresh/" + original).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("extend-request.json")))
                .andExpect(status().isOk());
        assertCalendar(original, Instant.parse("2025-01-06T05:00:00Z"),
                "FREQ=WEEKLY;BYDAY=MO;UNTIL=20250203T050000Z");
        MvcResult result = mvc.perform(delete(URL + "/" + original)
                        .param("from", "08-01-2025").param("to", "14-01-2025")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.size()).isEqualTo(2);
        assertThat(body.get(0).path("id").asText()).isEqualTo(original);
        assertThat(body.get(0).path("status").asText()).isEqualTo("UPDATED");
        String createdId = body.get(1).path("id").asText();
        assertThat(createdId).matches("[0-9a-f]{24}").isNotEqualTo(original);
        assertThat(body.get(1).path("status").asText()).isEqualTo("CREATED");
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json")
                        .replace("${originalId}", original).replace("${createdId}", createdId)));
        assertThat(api.filtered(V1TestApi.MASSES).size()).isEqualTo(2);
        JsonNode before = api.getEntity(V1TestApi.MASSES, original);
        JsonNode after = api.getEntity(V1TestApi.MASSES, createdId);
        assertThat(before.path("startDate").asText()).isEqualTo("01/06/2025");
        assertThat(before.path("endDate").asText()).isEqualTo("01/07/2025");
        assertThat(after.path("startDate").asText()).isEqualTo("01/20/2025");
        assertThat(after.path("endDate").asText()).isEqualTo("02/03/2025");
        assertThat(before.path("days")).isEqualTo(json.readTree("[1]"));
        assertThat(after.path("days")).isEqualTo(json.readTree("[1]"));
        assertCalendar(original, Instant.parse("2025-01-06T05:00:00Z"),
                "FREQ=WEEKLY;BYDAY=MO;UNTIL=20250107T205959Z");
        assertCalendar(createdId, Instant.parse("2025-01-20T05:00:00Z"),
                "FREQ=WEEKLY;BYDAY=MO;UNTIL=20250203T050000Z");
        mvc.perform(put(URL + "/refresh/" + createdId).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("refresh-request.json")))
                .andExpect(status().isOk());
        JsonNode refreshed = api.getEntity(URL, createdId);
        assertThat(refreshed.path("startDate").asText()).isEqualTo("01/20/2025");
        assertThat(refreshed.path("days")).isEqualTo(after.path("days"));
        assertThat(refreshed.path("endDate")).isEqualTo(after.path("endDate"));
        assertThat(refreshed.path("time")).isEqualTo(after.path("time"));
        assertThat(refreshed.path("notes").asText()).isEqualTo("Updated after split");
    }

    @MongoData("mass-mockmvc/refreshPreservesRequestedWeekdayOrderAfterIntervalRemoval/mongo.json")
    @Test void refreshPreservesRequestedWeekdayOrderAfterIntervalRemoval() throws Exception {
        String id = "000000000000000000000001";
        mvc.perform(delete(URL + "/" + id).header("X-Api-Key", KEY)
                        .param("from", "06-01-2025").param("to", "16-01-2025"))
                .andExpect(status().isOk());
        JsonNode before = api.getEntity(URL, id);
        assertThat(before.path("startDate").asText()).isEqualTo("01/17/2025");
        assertThat(before.path("days")).isEqualTo(json.readTree("[1,5]"));

        assertJson(mvc.perform(put(URL + "/refresh/" + id).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isOk()).andReturn(), id);
        JsonNode after = api.getEntity(URL, id);
        assertThat(after.path("startDate")).isEqualTo(before.path("startDate"));
        assertThat(after.path("endDate")).isEqualTo(before.path("endDate"));
        assertThat(after.path("days")).isEqualTo(json.readTree("[5,1]"));
    }

    @MongoData("mass-mockmvc/removeMiddlePreservesStartAndActualOccurrences/mongo.json")
    @Test void removeMiddlePreservesStartAndActualOccurrences() throws Exception {
        String parish = "000000000000000000000001";
        String id = "000000000000000000000001";
        MvcResult deletion = mvc.perform(delete(URL + "/" + id).header("X-Api-Key", KEY)
                        .param("from", "08-01-2053").param("to", "14-01-2053"))
                .andExpect(status().isOk()).andReturn();
        JsonNode changes = json.readTree(deletion.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(changes.size()).isEqualTo(2);
        String rightId = changes.get(1).path("id").asText();
        assertThat(rightId).matches("[0-9a-f]{24}").isNotEqualTo(id);
        assertThat(changes).isEqualTo(json.readTree(fixture("response.json")
                .replace("${originalId}", id).replace("${createdId}", rightId)));

        JsonNode left = api.getEntity(URL, id);
        JsonNode right = api.getEntity(URL, rightId);
        assertThat(left.path("startDate").asText()).isEqualTo("01/03/2053");
        assertThat(left.path("endDate").asText()).isEqualTo("01/07/2053");
        assertThat(right.path("startDate").asText()).isEqualTo("01/17/2053");
        assertThat(right.path("endDate").isNull()).isTrue();
        assertThat(left.path("days")).isEqualTo(json.readTree("[5,1]"));
        assertThat(right.path("days")).isEqualTo(json.readTree("[5,1]"));
        var leftCalendar = masses.findById(id).orElseThrow().getCalendar();
        var rightCalendar = masses.findById(rightId).orElseThrow().getCalendar();
        assertThat(leftCalendar.timezone()).isEqualTo("Europe/Minsk");
        assertThat(rightCalendar.timezone()).isEqualTo("Europe/Minsk");
        assertThat(leftCalendar.exdates()).containsExactly(Instant.parse("2053-01-06T05:00:00Z"));
        assertThat(rightCalendar.exdates()).containsExactly(Instant.parse("2053-01-20T05:00:00Z"));
        assertWeekDates(parish, "06-01-2053");
        assertWeekDates(parish, "13-01-2053", "01/17/2053");
        assertWeekDates(parish, "20-01-2053", "01/24/2053");
    }

    private void assertWeekDates(String parish, String date, String... expected) throws Exception {
        MvcResult result = mvc.perform(get(URL + "/week").param("parishId", parish).param("date", date))
                .andExpect(status().isOk()).andReturn();
        JsonNode week = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(week.path("schedule").values()).extracting(day -> day.path("date").asText())
                .containsExactly(expected);
    }

    @MongoData("mass-mockmvc/removeBeginningDeletesSeriesWhenNoOccurrenceRemains/mongo.json")
    @Test void removeBeginningDeletesSeriesWhenNoOccurrenceRemains() throws Exception {
        String id = "000000000000000000000001";
        assertJson(mvc.perform(delete(URL + "/" + id).header("X-Api-Key", KEY)
                        .param("from", "06-01-2025").param("to", "10-01-2025"))
                .andExpect(status().isOk()).andReturn(), id);
        api.expectMissing(URL, id);
        assertThat(api.filtered(URL).size()).isZero();
    }

    @MongoData("mass-mockmvc/removeStartOfPeriodicMassKeepsOriginalId/mongo.json")
    @Test void removeStartOfPeriodicMassKeepsOriginalId() throws Exception {
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(delete(URL + "/" + mass).param("from", "06-01-2025")
                        .param("to", "07-01-2025").header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.size()).isEqualTo(1);
        assertThat(body.get(0).path("id").asText()).isEqualTo(mass);
        assertThat(body.get(0).path("status").asText()).isEqualTo("UPDATED");
        assertThat(api.filtered(V1TestApi.MASSES).size()).isEqualTo(1);
        JsonNode remaining = api.getEntity(V1TestApi.MASSES, mass);
        assertThat(remaining.path("startDate").asText()).isEqualTo("01/13/2025");
        assertThat(remaining.path("endDate").asText()).isEqualTo("01/31/2025");
        assertThat(remaining.path("days")).isEqualTo(json.readTree("[1]"));
    }

    @MongoData("mass-mockmvc/removeOnlyWeekdayDeletesShortPeriodicRemainder/mongo.json")
    @Test void removeOnlyWeekdayDeletesShortPeriodicRemainder() throws Exception {
        String mass = "000000000000000000000001";

        MvcResult result = mvc.perform(delete(URL + "/" + mass)
                        .param("from", "06-01-2025").param("to", "06-01-2025")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();

        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", mass)));
        api.expectMissing(V1TestApi.MASSES, mass);
    }

    @MongoData("mass-mockmvc/removeEndOfPeriodicMassKeepsOriginalId/mongo.json")
    @Test void removeEndOfPeriodicMassKeepsOriginalId() throws Exception {
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(delete(URL + "/" + mass).param("from", "25-01-2025")
                        .param("to", "31-01-2025").header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.size()).isEqualTo(1);
        assertThat(body.get(0).path("id").asText()).isEqualTo(mass);
        assertThat(body.get(0).path("status").asText()).isEqualTo("UPDATED");
        assertThat(api.filtered(V1TestApi.MASSES).size()).isEqualTo(1);
        JsonNode remaining = api.getEntity(V1TestApi.MASSES, mass);
        assertThat(remaining.path("startDate").asText()).isEqualTo("01/06/2025");
        assertThat(remaining.path("endDate").asText()).isEqualTo("01/24/2025");
        assertThat(remaining.path("days")).isEqualTo(json.readTree("[1]"));
    }

    @Test void filterRequiresExpression() throws Exception {
        MvcResult result = mvc.perform(get(URL).header("X-Api-Key", KEY)).andExpect(status().isBadRequest()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString())).isEqualTo(json.readTree(fixture("response.json")));
    }

    @Test void malformedFilterIsRejected() throws Exception {
        MvcResult result = mvc.perform(get(URL).param("filter", "parishId==").header("X-Api-Key", KEY))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString()).path("errors").isEmpty()).isTrue();
    }

    @Test void unknownParishWeekKeysReturn404() throws Exception {
        mvc.perform(get(URL + "/parish-week").param("apiKey", "unknown"))
                .andExpect(status().isNotFound());
        mvc.perform(get(URL + "/parish-week").header("parish-week-api-key", "unknown"))
                .andExpect(status().isNotFound());
    }

    @MongoData("mass-mockmvc/duplicatePeriodicMassIsRejected/mongo.json")
    @Test void duplicatePeriodicMassIsRejected() throws Exception {
        String existing = "000000000000000000000001";
        String request = fixture("request.json");
        JsonNode expected = api.getEntity(V1TestApi.MASSES, existing);
        checkedModified(expected);
        assertThat(expected.path("time").asText()).isEqualTo("08:00");
        assertThat(expected.path("days")).isEqualTo(json.readTree("[5,1]"));
        assertThat(expected.path("startDate").asText()).isEqualTo("01/06/2025");
        assertThat(expected.path("endDate").asText()).isEqualTo("02/28/2025");
        assertThat(expected.path("notes").asText()).isEqualTo("Existing schedule");
        assertDuplicateMass(mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest()).andReturn(), expected);
        assertThat(masses.count()).isEqualTo(1);

        JsonNode editable = json.readTree(mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(request.replace("08:00", "09:00")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String editableId = editable.path("id").asText();
        assertDuplicateMass(mvc.perform(put(URL + "/{id}", editableId).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest()).andReturn(), expected);
        assertDuplicateMass(mvc.perform(put(URL + "/refresh/{id}", editableId).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("refresh-request.json")))
                .andExpect(status().isBadRequest()).andReturn(), expected);
        assertReadMatchesCreation(editableId, editable);
        assertThat(masses.count()).isEqualTo(2);
    }

    @Test void duplicateSingleMassIsRejected() throws Exception {
        String request = new ClassPathResource(
                "feature/mass/schedule/v1/duplicateSingleMassIsRejected/request.json")
                .getContentAsString(StandardCharsets.UTF_8);
        JsonNode created = json.readTree(mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertThat(created.path("singleStartTimestamp").asLong()).isEqualTo(1700000000L);
        checkedModified(created);
        assertDuplicateMass(mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest()).andReturn(), created);
        assertThat(masses.count()).isEqualTo(1);
    }

    private void assertDuplicateMass(MvcResult result, JsonNode expected) throws Exception {
        assertThat(result.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        JsonNode response = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        var errors = response.path("errors");
        assertThat(errors.size()).isEqualTo(1);
        var error = errors.get(0);
        assertThat(error.path("code").asText()).isEqualTo("MASS.011");
        assertThat(error.path("field").asText()).isEqualTo("time");
        assertThat(error.path("message").asText()).isEqualTo("not unique mass (see payload for details)");
        assertThat(error.path("payload").path("duplicateMass")).isEqualTo(expected);
    }

    @Test void invalidWeekdayIsRejected() throws Exception {
        mvc.perform(post(URL).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.MASSES).size()).isZero();
    }

    @MongoData("mass-mockmvc/filterReturnsMatchingMass/mongo.json")
    @Test void filterReturnsMatchingMass() throws Exception {
        String expected = "000000000000000000000001";
        MvcResult result = mvc.perform(get(URL).param("filter", "parishId==parish-1")
                        .param("offset", "0").param("limit", "1")
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        assertThat(body.size()).isEqualTo(1);
        assertThat(body.get(0).path("id").asText()).isEqualTo(expected);
    }

    @Test void mapReturnsIndexedCoordinates() throws Exception {
        when(meilisearchReader.searchNearestMasses(argThat(filter -> filter != null
                        && OffsetDateTime.parse("2024-06-24T00:00:00+03:00").equals(filter.dateTimeFrom())
                        && LocalDate.of(2024, 6, 24).equals(filter.dateTimeTo().toLocalDate()))))
                .thenReturn(SearchResult.builder().hits(List.of(indexedMass("city-1", "parish-1")))
                        .facetDistribution(Map.of()).build());
        MvcResult result = mvc.perform(get(URL + "/map")
                        .param("dateTimeFrom", "2024-06-24T00:00:00+03:00"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json")));
    }

    @MongoData("mass-mockmvc/mapReturnsUnapprovedParishes/mongo.json")
    @Test void mapReturnsUnapprovedParishes() throws Exception {
        String pending = "000000000000000000000001";
        when(meilisearchReader.searchNearestMasses(any(MassSearchFilter.class)))
                .thenReturn(SearchResult.builder().hits(List.of()).facetDistribution(Map.of()).build());
        MvcResult result = mvc.perform(get(URL + "/map")
                        .param("dateTimeFrom", "2024-06-24T00:00:00+03:00"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", pending)));
    }

    @Test void mapRequiresDateTimeFrom() throws Exception {
        MvcResult result = mvc.perform(get(URL + "/map")).andExpect(status().isBadRequest()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json")));
    }

    @Test void mapRejectsMalformedDateTimeFrom() throws Exception {
        MvcResult result = mvc.perform(get(URL + "/map").param("dateTimeFrom", "not-a-date"))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json")));
    }

    @MongoData("mass-mockmvc/mapPassesExplicitEndAndReturnsUnapprovedParish/mongo.json")
    @Test void mapPassesExplicitEndAndReturnsUnapprovedParish() throws Exception {
        String pending = "000000000000000000000001";
        when(meilisearchReader.searchNearestMasses(argThat(filter -> filter != null
                        && OffsetDateTime.parse("2024-06-25T12:00:00+03:00").equals(filter.dateTimeTo()))))
                .thenReturn(SearchResult.builder().hits(List.of()).facetDistribution(Map.of()).build());
        MvcResult result = mvc.perform(get(URL + "/map").param("dateTimeFrom", "2024-06-24T00:00:00+03:00")
                        .param("dateTimeTo", "2024-06-25T12:00:00+03:00"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", pending)));
    }

    @MongoData("mass-mockmvc/mapUnapprovedParishesCacheRefreshesAfterStateChange/mongo.json")
    @Test void mapUnapprovedParishesCacheRefreshesAfterStateChange() throws Exception {
        String pending = "000000000000000000000001";
        when(meilisearchReader.searchNearestMasses(any(MassSearchFilter.class)))
                .thenReturn(SearchResult.builder().hits(List.of()).facetDistribution(Map.of()).build());
        String path = URL + "/map";
        String date = "2024-06-24T00:00:00+03:00";
        JsonNode initial = json.readTree(mvc.perform(get(path).param("dateTimeFrom", date).param("lang", "be"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(initial).isEqualTo(json.readTree(fixture("initial-response.json").replace("${id}", pending)));
        JsonNode repeated = json.readTree(mvc.perform(get(path).param("dateTimeFrom", date).param("lang", "be"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(repeated).isEqualTo(initial);
        mvc.perform(put("/api/parish/{id}/state", pending).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("state-request.json")))
                .andExpect(status().isOk());
        assertThat(api.getEntity(V1TestApi.PARISHES, pending).path("state").asText())
                .isEqualTo("APPROVED");
        JsonNode after = json.readTree(mvc.perform(get(path).param("dateTimeFrom", date).param("lang", "be"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(after).isEqualTo(json.readTree(fixture("after-response.json")));
    }

    @Test void mapUnapprovedParishesCacheRefreshesAfterSaveAndDelete() throws Exception {
        when(meilisearchReader.searchNearestMasses(any(MassSearchFilter.class)))
                .thenReturn(SearchResult.builder().hits(List.of()).facetDistribution(Map.of()).build());
        String date = "2024-06-24T00:00:00+03:00";
        MvcResult empty = mvc.perform(get(URL + "/map").param("dateTimeFrom", date).param("lang", "be"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(empty.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("empty-response.json")));

        MvcResult creation = mvc.perform(post(V1TestApi.PARISHES).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("create-request.json")))
                .andExpect(status().isCreated()).andReturn();
        String pending = json.readTree(creation.getResponse().getContentAsString()).path("id").asText();
        assertThat(pending).matches("[0-9a-f]{24}");
        mvc.perform(put(V1TestApi.PARISHES + "/{id}/state", pending).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("state-request.json")))
                .andExpect(status().isOk());
        MvcResult added = mvc.perform(get(URL + "/map").param("dateTimeFrom", date).param("lang", "be"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(added.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("added-response.json").replace("${id}", pending)));

        mvc.perform(delete(V1TestApi.PARISHES + "/" + pending).header("X-Api-Key", KEY))
                .andExpect(status().isOk());
        MvcResult deleted = mvc.perform(get(URL + "/map").param("dateTimeFrom", date).param("lang", "be"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(deleted.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("empty-response.json")));
    }

    @Test void weekReturnsEmptyScheduleForUnknownParish() throws Exception {
        MvcResult result = mvc.perform(get(URL + "/week")
                        .param("parishId", "missing_parish_id")
                        .param("date", "24-06-2024"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json")));
    }

    @MongoData("mass-mockmvc/weekKeepsNavigationForParishWithoutMasses/mongo.json")
    @Test void weekKeepsNavigationForParishWithoutMasses() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";

        MvcResult result = mvc.perform(get(URL + "/week")
                        .param("parishId", parish).param("date", "24-06-2024")
                        .param("online", "true").param("rorate", "true").param("massLang", "pl"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${cityId}", city).replace("${parishId}", parish)));
    }

    @MongoData("mass-mockmvc/indexedWeekKeepsNavigationForParishWithoutMasses/mongo.json")
    @Test void indexedWeekKeepsNavigationForParishWithoutMasses() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";
        when(meilisearchReader.searchAllMasses(argThat(filter -> filter != null
                        && city.equals(filter.cityId())
                        && parish.equals(filter.parishId()))))
                .thenReturn(SearchResult.builder().hits(List.of()).facetDistribution(Map.of()).build());

        MvcResult result = mvc.perform(get(URL + "/week-indexed")
                        .cookie(new Cookie("cityId", city))
                        .param("parishId", parish).param("date", "24-06-2024")
                        .param("online", "true").param("rorate", "true").param("massLang", "pl"))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${cityId}", city).replace("${parishId}", parish)));
    }

    @MongoData("mass-mockmvc/weekDefaultsToTodayAndDefaultCityWithoutCookie/mongo.json")
    @Test void weekDefaultsToTodayAndDefaultCityWithoutCookie() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(get(URL + "/week"))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body).isEqualTo(json.readTree(fixture("response.json").replace("${cityId}", city)
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))
                .replace("${parishId}", parish)
                .replace("${massId}", mass)
                .replace("${lastModifiedDate}", checkedModified(body.path("schedule").get(0)
                        .path("massHours").get(0).path("data").get(0)))));
    }

    @MongoData("mass-mockmvc/cachedCityWeekAfterBulkDeleteHasNoMasses/mongo.json")
    @Test void cachedCityWeekAfterBulkDeleteHasNoMasses() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult first = mvc.perform(get(URL + "/week")).andExpect(status().isOk()).andReturn();
        JsonNode expected = json.readTree(fixture("response.json").replace("${cityId}", city)
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))
                .replace("${parishId}", parish)
                .replace("${massId}", mass)
                .replace("${lastModifiedDate}", checkedModified(json.readTree(first.getResponse()
                        .getContentAsString(StandardCharsets.UTF_8)).path("schedule").get(0)
                        .path("massHours").get(0).path("data").get(0))));
        assertThat(json.readTree(first.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(expected);
        MvcResult deletion = mvc.perform(delete(URL).param("parishId", parish)
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(deletion.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("delete-response.json").replace("${massId}", mass)));
        api.expectMissing(V1TestApi.MASSES, mass);
        assertThat(storedMass(mass)).isNull();
        MvcResult after = mvc.perform(get(URL + "/week")).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(after.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("schedule").isEmpty()).isTrue();
    }

    @MongoData("mass-mockmvc/cachedCityWeekExcludesParishAfterItBecomesPending/mongo.json")
    @Test void cachedCityWeekExcludesParishAfterItBecomesPending() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult first = mvc.perform(get(URL + "/week")).andExpect(status().isOk()).andReturn();
        JsonNode expected = json.readTree(fixture("response.json").replace("${cityId}", city)
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))
                .replace("${parishId}", parish)
                .replace("${massId}", mass)
                .replace("${lastModifiedDate}", checkedModified(json.readTree(first.getResponse()
                        .getContentAsString(StandardCharsets.UTF_8)).path("schedule").get(0)
                        .path("massHours").get(0).path("data").get(0))));
        assertThat(json.readTree(first.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(expected);
        MvcResult state = mvc.perform(put("/api/parish/{id}/state", parish)
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("state-request.json")))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(state.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("state-response.json").replace("${parishId}", parish)));
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("state").asText())
                .isEqualTo("PENDING");
        api.getEntity(V1TestApi.MASSES, mass);
        MvcResult after = mvc.perform(get(URL + "/week")).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(after.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("after-response.json").replace("${cityId}", city)));
    }

    @MongoData("mass-mockmvc/cachedCityWeekIncludesParishAfterItBecomesApproved/mongo.json")
    @Test void cachedCityWeekIncludesParishAfterItBecomesApproved() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult first = mvc.perform(get(URL + "/week")).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(first.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("before-response.json").replace("${cityId}", city)));
        MvcResult state = mvc.perform(put("/api/parish/{id}/state", parish)
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("state-request.json")))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(state.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("state-response.json").replace("${parishId}", parish)));
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("state").asText())
                .isEqualTo("APPROVED");
        api.getEntity(V1TestApi.MASSES, mass);
        MvcResult after = mvc.perform(get(URL + "/week")).andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(after.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body).isEqualTo(json.readTree(fixture("response.json").replace("${cityId}", city)
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))
                .replace("${parishId}", parish)
                .replace("${massId}", mass)
                .replace("${lastModifiedDate}", checkedModified(body.path("schedule").get(0)
                        .path("massHours").get(0).path("data").get(0)))));
    }

    @MongoData("mass-mockmvc/indexedWeekDefaultsToTodayAndDefaultCityWithoutCookie/mongo.json")
    @Test void indexedWeekDefaultsToTodayAndDefaultCityWithoutCookie() throws Exception {
        String city = "000000000000000000000001";
        when(meilisearchReader.searchAllMasses(argThat(filter -> filter != null
                        && city.equals(filter.cityId())
                        && OffsetDateTime.parse("2023-07-16T00:00:00+03:00").equals(filter.dateTimeFrom())
                        && LocalDate.of(2023, 7, 22).equals(filter.dateTimeTo().toLocalDate()))))
                .thenReturn(SearchResult.builder().hits(List.of()).facetDistribution(Map.of()).build());
        JsonNode body = json.readTree(mvc.perform(get(URL + "/week-indexed"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.path("startWeekDate").asText()).isEqualTo("07/16/2023");
        assertThat(body.path("schedule").isEmpty()).isTrue();
    }

    @MongoData("mass-mockmvc/weekWithoutParishUsesCityAndExcludesPendingParishes/mongo.json")
    @Test void weekWithoutParishUsesCityAndExcludesPendingParishes() throws Exception {
        String selected = "000000000000000000000001";
        String visible = "000000000000000000000001";
        JsonNode result = json.readTree(mvc.perform(get(URL + "/week")
                        .cookie(new Cookie("cityId", selected)).param("date", "24-06-2024"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(result.path("schedule").size()).isEqualTo(1);
        assertThat(result.path("schedule").get(0).path("massHours").get(0).path("data").get(0).path("id").asText())
                .isEqualTo(visible);
    }

    @MongoData("mass-mockmvc/weekReturnsApprovedParishMass/mongo.json")
    @Test void weekReturnsApprovedParishMass() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(get(URL + "/week")
                        .param("parishId", parish).param("date", "24-06-2024"))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))
                .replace("${parishId}", parish)
                .replace("${massId}", mass)
                .replace("${lastModifiedDate}", checkedModified(body.path("schedule").get(0).path("massHours").get(0).path("data").get(0)))));
    }

    @MongoData("mass-mockmvc/weekFiltersOnlineRorateAndLanguage/mongo.json")
    @Test void publicWeekIgnoresLanguageOptions() throws Exception {
        JsonNode body = json.readTree(mvc.perform(get(URL + "/week")
                        .param("parishId", "000000000000000000000001").param("date", "24-06-2024")
                        .param("includeMassLanguage", "true").param("massLang", "pl"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        JsonNode hours = body.path("schedule").get(0).path("massHours");
        assertThat(hours.size()).isEqualTo(4);
        for (JsonNode hour : hours) {
            assertThat(hour.path("data").get(0).has("langCode")).isFalse();
        }
        JsonNode guided = body.path("nav").path("guided");
        assertThat(guided.has("lang")).isFalse();
        assertThat(guided.has("online")).isTrue();
        assertThat(guided.has("rorate")).isTrue();
    }

    @Test void adminWeekRequiresAnAuthorizedUser() throws Exception {
        mvc.perform(get(URL + "/admin/week").param("parishId", "parish").param("date", "24-06-2024"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(URL + "/admin/week").param("parishId", "parish").param("date", "24-06-2024").header("x-api-key", KEY))
                .andExpect(status().isForbidden());
        mvc.perform(get(URL + "/admin/week").param("parishId", "parish").param("date", "24-06-2024").with(jwt()))
                .andExpect(status().isForbidden());
    }

    @MongoData("mass-mockmvc/weekFiltersOnlineRorateAndLanguage/mongo.json")
    @Test void adminWeekIncludesLanguageForAdminsAndVolunteers() throws Exception {
        for (String role : List.of("ROLE_ADMIN", "ROLE_VOLUNTEER")) {
            JsonNode body = json.readTree(mvc.perform(get(URL + "/admin/week")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role)))
                            .param("parishId", "000000000000000000000001").param("date", "24-06-2024"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertThat(body.path("startWeekDate").asText()).isEqualTo("06/24/2024");
            JsonNode hours = body.path("schedule").get(0).path("massHours");
            assertThat(hours.size()).isEqualTo(4);
            assertThat(hours.get(0).path("data").get(0).path("langCode").asText()).isEqualTo("be");
            assertThat(hours.get(2).path("data").get(0).path("langCode").asText()).isEqualTo("pl");
        }
    }

    @MongoData("mass-mockmvc/weekIncludesPendingParishOnlyWhenRequested/mongo.json")
    @Test void pendingParishLanguageIsOnlyAvailableInAdminWeek() throws Exception {
        String parish = "000000000000000000000001";
        JsonNode admin = json.readTree(mvc.perform(get(URL + "/admin/week")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_VOLUNTEER")))
                        .param("parishId", parish).param("date", "24-06-2024"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(admin.at("/schedule/0/massHours/0/data/0/langCode").asText()).isEqualTo("be");

        JsonNode site = json.readTree(mvc.perform(get(URL + "/week")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .param("parishId", parish).param("date", "24-06-2024")
                        .param("includeMassLanguage", "true").header("x-show-pending", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(site.at("/schedule/0/massHours/0/data/0/id").asText()).isEqualTo("000000000000000000000001");
        assertThat(site.at("/schedule/0/massHours/0/data/0").has("langCode")).isFalse();
        assertThat(site.at("/nav/guided").has("lang")).isFalse();
    }

    @MongoData("mass-mockmvc/weekFiltersOnlineRorateAndLanguage/mongo.json")
    @Test void weekFiltersOnlineAndRorateOnly() throws Exception {
        JsonNode body = json.readTree(mvc.perform(get(URL + "/week")
                        .param("parishId", "000000000000000000000001").param("date", "24-06-2024")
                        .param("online", "true").param("rorate", "true").param("massLang", "be"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.path("schedule").size()).isEqualTo(1);
        assertThat(body.path("schedule").get(0).path("massHours").size()).isEqualTo(2);
        JsonNode selected = body.path("nav").path("selected");
        assertThat(selected.path("online").path("value").asText()).isEqualTo("true");
        assertThat(selected.path("rorate").path("value").asText()).isEqualTo("true");
        assertThat(selected.has("lang")).isFalse();
    }

    @MongoData("mass-mockmvc/weekIncludesPendingParishOnlyWhenRequested/mongo.json")
    @Test void weekIncludesPendingParishOnlyWhenRequested() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        JsonNode hidden = json.readTree(mvc.perform(get(URL + "/week")
                        .param("parishId", parish).param("date", "24-06-2024"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(hidden.path("schedule").isEmpty()).isTrue();
        JsonNode shown = json.readTree(mvc.perform(get(URL + "/week")
                        .param("parishId", parish).param("date", "24-06-2024")
                        .header("x-show-pending", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(shown.path("schedule").size()).isEqualTo(1);
        assertThat(shown.path("schedule").get(0).path("massHours").get(0).path("data").get(0).path("id").asText())
                .isEqualTo(mass);
    }

    @MongoData("mass-mockmvc/indexedWeekReturnsIndexedMass/mongo.json")
    @Test void indexedWeekReturnsIndexedMass() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";
        when(meilisearchReader.searchAllMasses(argThat(filter -> filter != null
                        && city.equals(filter.cityId())
                        && parish.equals(filter.parishId())
                        && LocalDate.of(2024, 6, 24).equals(filter.dateTimeFrom().toLocalDate())
                        && LocalDate.of(2024, 6, 30).equals(filter.dateTimeTo().toLocalDate())
                        && filter.online() == null
                        && filter.rorate() == null
                        && filter.lang() == null)))
                .thenReturn(SearchResult.builder().hits(List.of(indexedMass(city, parish)))
                        .facetDistribution(Map.of()).build());
        MvcResult result = mvc.perform(get(URL + "/week-indexed")
                        .param("parishId", parish)
                        .cookie(new Cookie("cityId", city))
                        .param("date", "24-06-2024"))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${cityId}", city).replace("${parishId}", parish)
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))));
    }

    @MongoData("mass-mockmvc/indexedWeekPassesFilters/mongo.json")
    @Test void indexedWeekPassesFilters() throws Exception {
        String city = "000000000000000000000001";
        String parish = "000000000000000000000001";
        SearchResultItem hit = new SearchResultItem("record-1", "mass-1", 60,
                LocalDateTime.of(2024, 6, 24, 8, 0),
                new by.imsha.meilisearch.model.Parish(parish, true, "APPROVED"),
                "Morning mass", "be", true, true,
                new by.imsha.meilisearch.model.City(city), null,
                new Geo(53.9, 27.57), 120L);
        when(meilisearchReader.searchAllMasses(argThat(filter -> filter != null
                        && Boolean.TRUE.equals(filter.online())
                        && Boolean.TRUE.equals(filter.rorate())
                        && filter.lang() == null)))
                .thenReturn(SearchResult.builder().hits(List.of(hit)).facetDistribution(Map.of("lang", Map.of("be", 1))).build());
        JsonNode result = json.readTree(mvc.perform(get(URL + "/week-indexed")
                        .cookie(new Cookie("cityId", city)).param("date", "24-06-2024")
                        .param("online", "true").param("rorate", "true").param("massLang", "be")
                        .param("includeMassLanguage", "true").header("x-show-pending", "false"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(result.path("schedule").size()).isEqualTo(1);
        assertThat(result.at("/schedule/0/massHours/0/data/0").has("langCode")).isFalse();
        assertThat(result.at("/nav/guided").has("lang")).isFalse();
        assertThat(result.at("/nav/selected").has("lang")).isFalse();
    }

    @MongoData("mass-mockmvc/parishWeekQueryKeyReturnsSchedule/mongo.json")
    @Test void parishWeekQueryKeyReturnsSchedule() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(get(URL + "/parish-week").param("apiKey", "123"))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        JsonNode data = body.get(0).path("massHours").get(0).path("data").get(0);
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))
                .replace("${parishId}", parish)
                .replace("${massId}", mass)
                .replace("${lastModifiedDate}", checkedModified(data))));
    }

    @MongoData("mass-mockmvc/parishWeekHeaderKeyReturnsSchedule/mongo.json")
    @Test void parishWeekHeaderKeyReturnsSchedule() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(get(URL + "/parish-week").header("parish-week-api-key", "123"))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        JsonNode data = body.get(0).path("massHours").get(0).path("data").get(0);
        assertThat(body).isEqualTo(json.readTree(fixture("response.json")
                .replace("${lastConfirmRelevance}", parishConfirmation(parish))
                .replace("${parishId}", parish)
                .replace("${massId}", mass)
                .replace("${lastModifiedDate}", checkedModified(data))));
    }
}
