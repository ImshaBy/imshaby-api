package by.imsha.rest;

import by.imsha.testing.mongo.MongoData;
import by.imsha.Application;
import by.imsha.utils.DateTimeProvider;
import by.imsha.infrastructure.persistence.city.repository.CityRepository;
import by.imsha.infrastructure.persistence.mass.repository.MassRepository;
import by.imsha.infrastructure.persistence.parish.repository.ParishRepository;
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
import org.springframework.cache.CacheManager;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(classes = Application.class)
@org.springframework.context.annotation.Import(FixedClockTestConfiguration.class)
@AutoConfigureMockMvc
@ActiveProfiles({"test", "qa"})
@Execution(ExecutionMode.SAME_THREAD)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public class ParishControllerMockMvcIT {
    protected String baseUrl() {
        return "/api/parish";
    }

    private static final String KEY = "TEST_API_KEY";
    @Container static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:7.0").withExposedPorts(27017);
    static final WireMockServer IDENTITY = new WireMockServer(WireMockConfiguration.options().dynamicPort());
    static { IDENTITY.start(); }
    @AfterAll static void stopStub() { IDENTITY.stop(); }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        if (!IDENTITY.isRunning()) {
            IDENTITY.start();
        }
        registry.add("spring.mongodb.uri", () -> "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017) + "/imshaby_parish_mockmvc");
        registry.add("fusionauth.url", IDENTITY::baseUrl);
        registry.add("fusionauthPublic.url", IDENTITY::baseUrl);
    }

    @Autowired protected MockMvc mvc;
    @MockitoSpyBean DateTimeProvider dateTimeProvider;
    @Autowired ParishRepository parishes;
    @Autowired MassRepository masses;
    @Autowired CityRepository cities;
    @Autowired CacheManager caches;
    @Autowired ObjectMapper json;
    private V1TestApi api;
    private String directory;

    @BeforeEach void isolate(TestInfo info) {
        directory = "parish-mockmvc/" + info.getTestMethod().orElseThrow().getName() + "/";
        api = new V1TestApi(mvc, json);
        parishes.deleteAll();
        masses.deleteAll();
        cities.deleteAll();
        caches.getCacheNames().forEach(name -> caches.getCache(name).clear());
        IDENTITY.resetAll();
        when(dateTimeProvider.nowSystemDefaultZone()).thenReturn(LocalDateTime.of(2023, 7, 16, 16, 43, 1));
    }
    private String fixture(String name) throws Exception {
        return new ClassPathResource(directory + name).getContentAsString(StandardCharsets.UTF_8);
    }
    private void assertJson(MvcResult result, String id) throws Exception {
        assertThat(result.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", id).replace("/api/parish", baseUrl())));
    }

    @Test void createOverridesRequestedState() throws Exception {
        MvcResult result = mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        String id = body.path("id").asText();
        assertThat(id).matches("[0-9a-f]{24}");
        assertThat(body.path("state").asText()).isEqualTo("INITIAL");
        assertThat(api.getEntity(V1TestApi.PARISHES, id).path("state").asText()).isEqualTo("INITIAL");
        assertThat(api.getEntity(V1TestApi.PARISHES, id).path("lastConfirmRelevance").asText()).isNotBlank();
    }

    @Test void missingNameIsRejected() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @MongoData("parish-mockmvc/getExistingAndMissingParish/mongo.json")
    @Test void getExistingAndMissingParish() throws Exception {
        String parish = "000000000000000000000001";
        MvcResult found = mvc.perform(get(baseUrl() + "/" + parish).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(found.getResponse().getContentAsString());
        assertThat(body.path("id").asText()).isEqualTo(parish);
        assertThat(body.path("name").asText()).isEqualTo("St. Mary");
        mvc.perform(get(baseUrl() + "/000000000000000000000000").header("X-Api-Key", KEY))
                .andExpect(status().isNotFound());
    }

    @MongoData("parish-mockmvc/getByUserFindsParish/mongo.json")
    @Test void getByUserFindsParish() throws Exception {
        String parish = "000000000000000000000001";
        MvcResult result = mvc.perform(get(baseUrl() + "/user/user-1").header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString()).path("id").asText())
                .isEqualTo(parish);
        mvc.perform(get(baseUrl() + "/user/missing").header("X-Api-Key", KEY))
                .andExpect(status().isNotFound());
    }

    @MongoData("parish-mockmvc/getAndUpdateState/mongo.json")
    @Test void getAndUpdateState() throws Exception {
        String parish = "000000000000000000000001";
        assertJson(mvc.perform(get(baseUrl() + "/" + parish + "/state"))
                .andExpect(status().isOk()).andReturn(), parish);
        MvcResult updated = mvc.perform(put(baseUrl() + "/" + parish + "/state")
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("request.json")))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(updated.getResponse().getContentAsString()).path("status").asText())
                .isEqualTo("UPDATED");
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("state").asText()).isEqualTo("APPROVED");
    }

    @MongoData("parish-mockmvc/missingStateIsRejectedWithoutWrite/mongo.json")
    @Test void missingStateIsRejectedWithoutWrite() throws Exception {
        String parish = "000000000000000000000001";
        mvc.perform(put(baseUrl() + "/" + parish + "/state")
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("state").asText()).isEqualTo("INITIAL");
    }

    @MongoData("parish-mockmvc/anonymousCannotCreateOrDelete/mongo.json")
    @Test void anonymousCannotCreateOrDelete() throws Exception {
        String parish = "000000000000000000000001";
        mvc.perform(post(baseUrl()).contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete(baseUrl() + "/" + parish)).andExpect(status().isUnauthorized());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isEqualTo(1);
    }

    @MongoData("parish-mockmvc/stateWriteRequiresAuthentication/mongo.json")
    @Test void stateWriteRequiresAuthentication() throws Exception {
        String parish = "000000000000000000000001";
        mvc.perform(put(baseUrl() + "/" + parish + "/state")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"state\":\"APPROVED\"}"))
                .andExpect(status().isUnauthorized());
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("state").asText()).isEqualTo("INITIAL");
    }

    @MongoData("parish-mockmvc/updateChangesProvidedFieldsAndKeepsOthers/mongo.json")
    @Test void updateChangesProvidedFieldsAndKeepsOthers() throws Exception {
        String parish = "000000000000000000000001";
        MvcResult result = mvc.perform(put(baseUrl() + "/" + parish).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isOk()).andReturn();
        assertJson(result, parish);
        JsonNode updated = api.getEntity(V1TestApi.PARISHES, parish);
        assertThat(updated.path("name").asText()).isEqualTo("St. Joseph");
        assertThat(updated.path("cityId").asText()).isEqualTo("city-1");
        assertThat(updated.path("key").asText()).isEqualTo("st-mary");
    }

    @Test void updateMissingParishDoesNotCreateIt() throws Exception {
        mvc.perform(put(baseUrl() + "/000000000000000000000000").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isNotFound());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @MongoData("parish-mockmvc/localizeParishPersistsLanguageAndValues/mongo.json")
    @Test void localizeParishPersistsLanguageAndValues() throws Exception {
        String parish = "000000000000000000000001";
        MvcResult result = mvc.perform(put(baseUrl() + "/" + parish + "/lang/be")
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("request.json")))
                .andExpect(status().isOk()).andReturn();
        assertJson(result, parish);
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("localizedInfo").path("be").path("name").asText())
                .isEqualTo("Святая Марыя");
    }

    @MongoData("parish-mockmvc/emptyLocalizedNameIsRejectedWithoutWrite/mongo.json")
    @Test void emptyLocalizedNameIsRejectedWithoutWrite() throws Exception {
        String parish = "000000000000000000000001";
        mvc.perform(put(baseUrl() + "/" + parish + "/lang/be")
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.getEntity(baseUrl(), parish).path("localizedInfo")).isEqualTo(json.readTree("{}"));
    }

    @MongoData("parish-mockmvc/deleteParishAndRejectUnknownId/mongo.json")
    @Test void deleteParishAndRejectUnknownId() throws Exception {
        String parish = "000000000000000000000001";
        assertJson(mvc.perform(delete(baseUrl() + "/" + parish).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn(), parish);
        api.expectMissing(V1TestApi.PARISHES, parish);
        mvc.perform(delete(baseUrl() + "/000000000000000000000000").header("X-Api-Key", KEY))
                .andExpect(status().isNotFound());
    }

    @MongoData("parish-mockmvc/confirmRelevanceUpdatesStoredTimestamp/mongo.json")
    @Test void confirmRelevanceUpdatesStoredTimestamp() throws Exception {
        String parish = "000000000000000000000001";
        assertThat(api.getEntity(baseUrl(), parish).path("lastConfirmRelevance").asText()).isEqualTo("16-07-2023 16:43:01");
        when(dateTimeProvider.nowSystemDefaultZone()).thenReturn(LocalDateTime.ofInstant(Instant.parse("2023-07-17T07:00:00Z"), ZoneId.systemDefault()));
        MvcResult result = mvc.perform(post(baseUrl() + "/" + parish + "/confirm-relevance")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        assertJson(result, parish);
        assertThat(api.getEntity(V1TestApi.PARISHES, parish).path("lastConfirmRelevance").asText()).isEqualTo("17-07-2023 10:00:00");
    }

    @Test void confirmRelevanceRejectsUnknownId() throws Exception {
        mvc.perform(post(baseUrl() + "/000000000000000000000000/confirm-relevance")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isNotFound());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @MongoData("parish-mockmvc/cascadeDeleteRemovesRelatedMass/mongo.json")
    @Test void cascadeDeleteRemovesRelatedMass() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult result = mvc.perform(delete(baseUrl() + "/" + parish).param("cascade", "true")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        assertThat(body.path("id").asText()).isEqualTo(parish);
        assertThat(body.path("status").asText()).isEqualTo("DELETED");
        assertThat(body.path("relatedEntities").size()).isEqualTo(1);
        assertThat(body.path("relatedEntities").get(0).path("id").asText()).isEqualTo(mass);
        api.expectMissing(V1TestApi.MASSES, mass);
        api.expectMissing(V1TestApi.PARISHES, parish);
    }

    @MongoData("parish-mockmvc/plainDeleteKeepsRelatedMass/mongo.json")
    @Test void plainDeleteKeepsRelatedMass() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        mvc.perform(delete(baseUrl() + "/" + parish).header("X-Api-Key", KEY))
                .andExpect(status().isOk());
        api.getEntity(V1TestApi.MASSES, mass);
        api.expectMissing(V1TestApi.PARISHES, parish);
    }

    @Test void invalidEmailIsRejectedWithoutWrite() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @MongoData("parish-mockmvc/filterReturnsMatchingParish/mongo.json")
    @Test void filterReturnsMatchingParish() throws Exception {
        String expected = "000000000000000000000001";
        MvcResult result = mvc.perform(get(baseUrl()).param("filter", "key==st-mary")
                        .param("offset", "0").param("limit", "1")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        assertThat(body.size()).isEqualTo(1);
        assertThat(body.get(0).path("id").asText()).isEqualTo(expected);
    }

    @Test void filterRequiresExpression() throws Exception {
        MvcResult result = mvc.perform(get(baseUrl()).header("X-Api-Key", KEY))
                .andExpect(status().isBadRequest()).andReturn();
        assertJson(result, "");
    }

    @Test void malformedFilterIsRejected() throws Exception {
        MvcResult result = mvc.perform(get(baseUrl()).param("filter", "state===PENDING")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString()).path("errors").isEmpty()).isTrue();
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @MongoData("parish-mockmvc/filterPagesContainEachMatchingParishOnce/mongo.json")
    @Test void filterPagesContainEachMatchingParishOnce() throws Exception {
        String first = "000000000000000000000001";
        String second = "000000000000000000000002";

        JsonNode pageOne = json.readTree(mvc.perform(get(baseUrl()).param("filter", "cityId==city-1")
                        .param("offset", "0").param("limit", "1").param("sort", "+name")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode pageTwo = json.readTree(mvc.perform(get(baseUrl()).param("filter", "cityId==city-1")
                        .param("offset", "1").param("limit", "1").param("sort", "+name")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode pageThree = json.readTree(mvc.perform(get(baseUrl()).param("filter", "cityId==city-1")
                        .param("offset", "2").param("limit", "1").param("sort", "+name")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(pageOne.size()).isEqualTo(1);
        assertThat(pageTwo.size()).isEqualTo(1);
        assertThat(pageThree.size()).isZero();
        assertThat(pageOne.get(0).path("id").asText()).isEqualTo(first);
        assertThat(pageTwo.get(0).path("id").asText()).isEqualTo(second);
    }

    @Test void missingStateIsRejectedOnCreate() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @Test void missingCityIsRejectedOnCreate() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @Test void invalidLastModifiedEmailIsRejected() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @Test void invalidLatitudeIsRejected() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @MongoData("parish-mockmvc/rejectedUpdateKeepsCachedParish/mongo.json")
    @Test void rejectedUpdateKeepsCachedParish() throws Exception {
        String id = "000000000000000000000001";
        String url = baseUrl() + "/" + id;
        String before = mvc.perform(get(url).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        mvc.perform(put(url).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isInternalServerError());

        assertThat(parishes.findParishByKey("st-mary").orElseThrow().getName()).isEqualTo("St. Mary");
        mvc.perform(get(url).header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(content().json(before));
    }

    @MongoData("parish-mockmvc/duplicateKeyIsRejectedWithoutReplacingParish/mongo.json")
    @Test void duplicateKeyIsRejectedWithoutReplacingParish() throws Exception {
        String existing = "000000000000000000000001";
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isInternalServerError());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isEqualTo(1);
        JsonNode unchanged = api.getEntity(V1TestApi.PARISHES, existing);
        assertThat(unchanged.path("name").asText()).isEqualTo("St. Mary");
        assertThat(unchanged.path("key").asText()).isEqualTo("st-mary");
    }

    @Test void expiredReturnsEmptyResultWhenThereAreNoParishes() throws Exception {
        MvcResult result = mvc.perform(get(baseUrl() + "/expired").header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).isEmpty();
    }

    @MongoData("parish-mockmvc/expiredGroupsPastAndSoonToExpireParishes/mongo.json")
    @Test void expiredGroupsPastAndSoonToExpireParishes() throws Exception {
        String expired = "000000000000000000000001";
        String almost = "000000000000000000000002";
        LocalDateTime reference = LocalDateTime.ofInstant(Instant.parse("2023-07-16T12:00:00Z"), ZoneId.systemDefault());
        MvcResult result;
        try (var clock = mockStatic(LocalDateTime.class, CALLS_REAL_METHODS)) {
            clock.when(LocalDateTime::now).thenReturn(reference);
            result = mvc.perform(get(baseUrl() + "/expired").header("X-Api-Key", KEY))
                    .andExpect(status().isOk()).andReturn();
        }
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.path("expiredParishes").size()).isEqualTo(1);
        assertThat(body.path("almostExpiredParishes").size()).isEqualTo(1);
        assertThat(body.path("expiredParishes").get(0).path("id").asText()).isEqualTo(expired);
        assertThat(body.path("almostExpiredParishes").get(0).path("id").asText()).isEqualTo(almost);
        assertThat(body.path("expiredParishes").get(0).path("key").asText()).isEqualTo("st-mary");
        assertThat(body.path("almostExpiredParishes").get(0).path("key").asText()).isEqualTo("st-peter");
    }

    @Test void invalidLongitudeIsRejected() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @Test void malformedDateIsRejected() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isZero();
    }

    @Test void keyIsTrimmedOnCreate() throws Exception {
        MvcResult result = mvc.perform(post(baseUrl()).header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                .andExpect(status().isCreated()).andReturn();
        String id = json.readTree(result.getResponse().getContentAsString()).path("id").asText();
        assertThat(api.getEntity(V1TestApi.PARISHES, id).path("key").asText()).isEqualTo("st-mary");
    }

    @MongoData("parish-mockmvc/unavailableLocaleIsRejectedWithoutWrite/mongo.json")
    @Test void unavailableLocaleIsRejectedWithoutWrite() throws Exception {
        String parish = "000000000000000000000001";
        mvc.perform(put(baseUrl() + "/" + parish + "/lang/zz")
                        .header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("request.json")))
                .andExpect(status().isBadRequest());
        assertThat(api.getEntity(baseUrl(), parish).path("localizedInfo")).isEqualTo(json.readTree("{}"));
    }

    @MongoData("parish-mockmvc/weekExpiredReturnsApprovedParishWithStaleMass/mongo.json")
    @Test void weekExpiredReturnsApprovedParishWithStaleMass() throws Exception {
        String parish = "000000000000000000000001";
        MvcResult result = mvc.perform(get(baseUrl() + "/week/expired").param("date", "23-06-2018")
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", parish)));
    }

    @MongoData("parish-mockmvc/weekExpiredDefaultsToToday/mongo.json")
    @Test void weekExpiredDefaultsToToday() throws Exception {
        String parish = "000000000000000000000001";
        MvcResult result = mvc.perform(get(baseUrl() + "/week/expired").header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("${id}", parish)));
    }

    @MongoData("parish-mockmvc/cachedWeekExpiredAfterBulkMassDeleteIsEmpty/mongo.json")
    @Test void cachedWeekExpiredAfterBulkMassDeleteIsEmpty() throws Exception {
        String parish = "000000000000000000000001";
        String mass = "000000000000000000000001";
        MvcResult first = mvc.perform(get(baseUrl() + "/week/expired").param("date", "23-06-2018")
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        JsonNode expected = json.readTree(fixture("response.json").replace("${id}", parish));
        assertThat(json.readTree(first.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(expected);
        MvcResult deletion = mvc.perform(delete("/api/mass").param("parishId", parish)
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(deletion.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("delete-response.json").replace("${massId}", mass)));
        api.expectMissing(V1TestApi.MASSES, mass);
        assertThat(masses.findById(mass)).isEmpty();
        MvcResult after = mvc.perform(get(baseUrl() + "/week/expired").param("date", "23-06-2018")
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(after.getResponse().getContentAsString(StandardCharsets.UTF_8)).isEmpty()).isTrue();
    }

    @MongoData("parish-mockmvc/weekExpiredExcludesPendingAndDisabledParishes/mongo.json")
    @Test void weekExpiredExcludesPendingAndDisabledParishes() throws Exception {
        MvcResult result = mvc.perform(get(baseUrl() + "/week/expired").param("date", "23-06-2018")
                        .header("X-Api-Key", KEY)).andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(json.readTree(fixture("response.json").replace("/api/parish", baseUrl())));
        assertThat(api.filtered(V1TestApi.PARISHES).size()).isEqualTo(2);
        assertThat(api.filtered(V1TestApi.MASSES).size()).isEqualTo(2);
    }

    @Test void weekExpiredRejectsMalformedDate() throws Exception {
        mvc.perform(get(baseUrl() + "/week/expired").param("date", "not-a-date")
                        .header("X-Api-Key", KEY)).andExpect(status().isBadRequest());
    }

    @Test void anonymousCannotReadWeekExpired() throws Exception {
        mvc.perform(get(baseUrl() + "/week/expired").param("date", "23-06-2018"))
                .andExpect(status().isUnauthorized());
    }
}
