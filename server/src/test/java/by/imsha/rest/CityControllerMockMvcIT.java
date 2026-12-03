package by.imsha.rest;

import by.imsha.testing.mongo.MongoData;
import by.imsha.Application;
import by.imsha.infrastructure.persistence.city.repository.CityRepository;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(classes = Application.class)
@Import(FixedClockTestConfiguration.class)
@AutoConfigureMockMvc
@ActiveProfiles({"test", "qa"})
@Execution(ExecutionMode.SAME_THREAD)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public class CityControllerMockMvcIT {
    protected String baseUrl() {
        return "/api/cities";
    }

    private static final String API_KEY = "TEST_API_KEY";

    @Container
    static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:7.0").withExposedPorts(27017);

    // Feign clients are pointed at a controlled endpoint even though city requests do not call them.
    static final WireMockServer IDENTITY = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        IDENTITY.start();
    }

    @AfterAll
    static void stopIdentityStub() {
        IDENTITY.stop();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        if (!IDENTITY.isRunning()) {
            IDENTITY.start();
        }
        registry.add("spring.mongodb.uri", () -> "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017) + "/imshaby_city_mockmvc");
        registry.add("fusionauth.url", IDENTITY::baseUrl);
        registry.add("fusionauthPublic.url", IDENTITY::baseUrl);
    }

    @Autowired protected MockMvc mvc;
    @Autowired CityRepository cities;
    @Autowired CacheManager cacheManager;
    @Autowired ObjectMapper objectMapper;
    private V1TestApi api;
    private String caseDirectory;

    @BeforeEach
    void isolate(TestInfo testInfo) {
        caseDirectory = "city-mockmvc/" + testInfo.getTestMethod().orElseThrow().getName() + "/";
        api = new V1TestApi(mvc, objectMapper);
        cities.deleteAll();
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
        IDENTITY.resetAll();
    }

    private String fixture(String name) throws Exception {
        return new ClassPathResource(caseDirectory + name).getContentAsString(StandardCharsets.UTF_8);
    }

    private JsonNode cityByKey(String key) throws Exception {
        for (JsonNode city : api.page(baseUrl()).path("content")) {
            if (city.path("key").asText().equals(key)) {
                return city;
            }
        }
        throw new AssertionError("City missing from HTTP list: " + key);
    }

    private void assertCity(String id, String name, String key) throws Exception {
        JsonNode city = api.getEntity(baseUrl(), id);
        assertThat(city.path("name").asText()).isEqualTo(name);
        assertThat(city.path("key").asText()).isEqualTo(key);
    }

    private void assertJson(MvcResult result, String resource, String id) throws Exception {
        assertThat(result.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        String expected = fixture(resource).replace("${id}", id == null ? "" : id).replace("/api/cities", baseUrl());
        assertThat(objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))
                .isEqualTo(objectMapper.readTree(expected));
    }

    private void assertJson(MvcResult result, String resource) throws Exception {
        assertJson(result, resource, null);
    }

    private ResultMatcher createdCity(String resource) {
        return result -> {
            JsonNode id = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("id");
            assertThat(id.isTextual()).isTrue();
            assertThat(id.asText()).matches("[0-9a-f]{24}");
            assertJson(result, resource, id.asText());
        };
    }

    private static void assertUnauthorized(MvcResult result) throws Exception {
        assertThat(result.getResponse().getContentAsString()).isEmpty();
        assertThat(result.getResponse().getContentType()).isNull();
        assertThat(result.getResponse().getHeader("WWW-Authenticate")).isEqualTo("Bearer");
    }

    private List<JsonNode> pageContent(MvcResult result, int expectedSize) throws Exception {
        assertThat(result.getResponse().getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        JsonNode page = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        List<String> fields = new ArrayList<>();
        fields.addAll(page.propertyNames());
        assertThat(fields).containsExactlyInAnyOrder(
                "content", "pageable", "last", "totalPages", "totalElements", "size", "number",
                "sort", "first", "numberOfElements", "empty");
        assertThat(page.path("pageable").path("pageNumber").asInt()).isEqualTo(page.path("number").asInt());
        assertThat(page.path("pageable").path("pageSize").asInt()).isEqualTo(page.path("size").asInt());
        assertThat(page.path("pageable").path("offset").asLong())
                .isEqualTo((long) page.path("number").asInt() * page.path("size").asInt());
        assertThat(page.path("empty").asBoolean()).isFalse();
        JsonNode content = page.path("content");
        assertThat(content.isArray()).isTrue();
        assertThat(content.size()).isEqualTo(expectedSize);
        List<JsonNode> elements = new ArrayList<>();
        content.forEach(elements::add);
        return elements;
    }

    @Nested class Create {
        @Test void validRequestPersistsCity() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-valid.json")))
                    .andExpect(status().isCreated())
                    .andExpect(createdCity("create-response.json"));
            assertThat(cityByKey("city-pilot").path("name").asText()).isEqualTo("Pilot city");
        }

        @Test void keyIsTrimmedBeforePersistenceAndSerialization() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("request.json")))
                    .andExpect(status().isCreated())
                    .andExpect(createdCity("response.json"));
            assertThat(cityByKey("city-trimmed").path("name").asText())
                    .isEqualTo("Trimmed key city");
        }

        @Test void missingNameReturnsValidationError() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-no-name.json")))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "validation-error.json"));
        }

        @Test void emptyNameReturnsValidationError() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("request.json")))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "error.json"));
            assertThat(api.page(baseUrl()).path("totalElements").asInt()).isZero();
        }

        @Test void createWhitespaceNamePassesNotEmptyValidation() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("request.json")))
                    .andExpect(status().isCreated())
                    .andExpect(createdCity("response.json"));
            assertThat(cityByKey("city-spaces").path("name").asText()).isEqualTo("   ");
        }

        @Test void emptyObjectReturnsValidationError() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("empty-object.json")))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "validation-error.json"));
        }

        @Test void unknownFieldsOnlyReturnValidationError() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-unknown-fields.json")))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "validation-error.json"));
        }

        @Test void secondCityWithoutKeyFails() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-no-key-first.json")))
                    .andExpect(status().isCreated())
                    .andExpect(createdCity("create-no-key-first-response.json"));
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-no-key-second.json")))
                    .andExpect(status().isInternalServerError())
                    .andDo(result -> assertJson(result, "create-duplicate-error.json"));
            assertThat(api.page(baseUrl()).path("totalElements").asInt()).isEqualTo(1);
            assertThat(api.page(baseUrl()).path("content").get(0).path("name").asText())
                    .isEqualTo("First city without key");
        }

        @MongoData("city-mockmvc/duplicateNameFails/mongo.json")
        @Test void duplicateNameFails() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-valid.json")))
                    .andExpect(status().isInternalServerError())
                    .andDo(result -> assertJson(result, "create-duplicate-error.json"));
            assertThat(api.page(baseUrl()).path("totalElements").asInt()).isEqualTo(1);
            assertThat(cityByKey("existing-key").path("name").asText()).isEqualTo("Pilot city");
        }

        @MongoData("city-mockmvc/duplicateKeyFailsAndDoesNotAddCity/mongo.json")
        @Test void duplicateKeyFailsAndDoesNotAddCity() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", API_KEY).contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-valid.json")))
                    .andExpect(status().isInternalServerError())
                    .andDo(result -> assertJson(result, "create-duplicate-error.json"));
            assertThat(api.page(baseUrl()).path("totalElements").asInt()).isEqualTo(1);
            assertThat(cityByKey("city-pilot").path("name").asText()).isEqualTo("Existing city");
        }

        @Test void anonymousCannotCreate() throws Exception {
            mvc.perform(post(baseUrl()).contentType(MediaType.APPLICATION_JSON).content(fixture("create-valid.json")))
                    .andExpect(status().isUnauthorized()).andDo(CityControllerMockMvcIT::assertUnauthorized);
            assertThat(api.page(baseUrl()).path("totalElements").asInt()).isZero();
        }

        @Test void invalidApiKeyCannotCreate() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", "wrong-key").contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("create-valid.json")))
                    .andExpect(status().isUnauthorized()).andDo(CityControllerMockMvcIT::assertUnauthorized);
            assertThat(api.page(baseUrl()).path("totalElements").asInt()).isZero();
        }

        @Test void internalApiKeyCanCreate() throws Exception {
            mvc.perform(post(baseUrl()).header("X-Api-Key", "TEST_INTERNAL_API_KEY")
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("create-valid.json")))
                    .andExpect(status().isCreated())
                    .andExpect(createdCity("create-response.json"));
        }
    }

    @Nested class ReadOne {
        @MongoData("city-mockmvc/existingCityIsReturned/mongo.json")
        @Test void existingCityIsReturned() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
        }

        @Test void readOneUnknownCityReturns404() throws Exception {
            mvc.perform(get(baseUrl() + "/missing").header("X-Api-Key", API_KEY))
                    .andExpect(status().isNotFound())
                    .andDo(result -> assertJson(result, "get-missing-error.json"));
        }

        @Test void anonymousCannotRead() throws Exception {
            mvc.perform(get(baseUrl() + "/missing")).andExpect(status().isUnauthorized()).andDo(CityControllerMockMvcIT::assertUnauthorized);
        }
    }

    @Nested class ReadList {
        @MongoData("city-mockmvc/pageBeyondLastIsEmptyButKeepsTotals/mongo.json")
        @Test void pageBeyondLastIsEmptyButKeepsTotals() throws Exception {
            mvc.perform(get(baseUrl() + "?page=5&size=2").header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json"));
        }

        @Test void emptyListUsesDefaultPagination() throws Exception {
            mvc.perform(get(baseUrl()).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json"));
        }

        @MongoData("city-mockmvc/pageAndSizeAreApplied/mongo.json")
        @Test void pageAndSizeAreApplied() throws Exception {
            String first = "000000000000000000000001";
            String second = "000000000000000000000002";
            String third = "000000000000000000000003";
            MvcResult firstPage = mvc.perform(get(baseUrl() + "?page=0&size=2").header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(2))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.size").value(2))
                    .andExpect(jsonPath("$.number").value(0))
                    .andExpect(jsonPath("$.first").value(true))
                    .andExpect(jsonPath("$.last").value(false))
                    .andExpect(jsonPath("$.numberOfElements").value(2))
                    .andReturn();
            MvcResult secondPage = mvc.perform(get(baseUrl() + "?page=1&size=2").header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.size").value(2))
                    .andExpect(jsonPath("$.number").value(1))
                    .andExpect(jsonPath("$.first").value(false))
                    .andExpect(jsonPath("$.last").value(true))
                    .andExpect(jsonPath("$.numberOfElements").value(1))
                    .andReturn();
            MvcResult completePage = mvc.perform(get(baseUrl() + "?page=0&size=3").header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk()).andReturn();
            JsonNode firstCity = api.getEntity(baseUrl(), first);
            JsonNode secondCity = api.getEntity(baseUrl(), second);
            JsonNode thirdCity = api.getEntity(baseUrl(), third);
            assertThat(pageContent(completePage, 3)).containsExactlyInAnyOrder(
                    firstCity,
                    secondCity,
                    thirdCity);
            for (JsonNode item : pageContent(firstPage, 2)) {
                assertThat(item).isIn(firstCity, secondCity, thirdCity);
            }
            for (JsonNode item : pageContent(secondPage, 1)) {
                assertThat(item).isIn(firstCity, secondCity, thirdCity);
            }
        }

        @Test void anonymousCannotList() throws Exception {
            mvc.perform(get(baseUrl())).andExpect(status().isUnauthorized()).andDo(CityControllerMockMvcIT::assertUnauthorized);
        }

        @Test void negativePageIsRejected() throws Exception {
            mvc.perform(get(baseUrl() + "?page=-1").header("X-Api-Key", API_KEY))
                    .andExpect(status().isBadRequest());
        }

        @Test void zeroSizeIsRejected() throws Exception {
            mvc.perform(get(baseUrl() + "?size=0").header("X-Api-Key", API_KEY))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested class Update {
        @MongoData("city-mockmvc/emptyObjectKeepsExistingCity/mongo.json")
        @Test void emptyObjectKeepsExistingCity() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
            assertCity(city, "Pilot city", "city-pilot");
        }

        @MongoData("city-mockmvc/duplicateNameDoesNotPersistPartialUpdate/mongo.json")
        @Test void duplicateNameDoesNotPersistPartialUpdate() throws Exception {
            String source = "000000000000000000000001";
            var before = api.page(baseUrl()).path("content").values();
            JsonNode beforeById = api.getEntity(baseUrl(), source);
            mvc.perform(put(baseUrl() + "/{id}", source).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                    .andExpect(status().isInternalServerError())
                    .andDo(result -> assertJson(result, "error.json", source));
            assertThat(api.getEntity(baseUrl(), source)).isEqualTo(beforeById);
            JsonNode after = api.page(baseUrl());
            assertThat(after.path("totalElements").asInt()).isEqualTo(2);
            assertThat(after.path("content")).containsExactlyInAnyOrderElementsOf(before);
        }

        @MongoData("city-mockmvc/duplicateKeyDoesNotPersistPartialUpdate/mongo.json")
        @Test void duplicateKeyDoesNotPersistPartialUpdate() throws Exception {
            String source = "000000000000000000000001";
            var before = api.page(baseUrl()).path("content").values();
            JsonNode beforeById = api.getEntity(baseUrl(), source);
            mvc.perform(put(baseUrl() + "/{id}", source).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                    .andExpect(status().isInternalServerError())
                    .andDo(result -> assertJson(result, "error.json", source));
            assertThat(api.getEntity(baseUrl(), source)).isEqualTo(beforeById);
            JsonNode after = api.page(baseUrl());
            assertThat(after.path("totalElements").asInt()).isEqualTo(2);
            assertThat(after.path("content")).containsExactlyInAnyOrderElementsOf(before);
        }

        @MongoData("city-mockmvc/omittedFieldsKeepTheirPreviousValues/mongo.json")
        @Test void omittedFieldsKeepTheirPreviousValues() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("name-only-request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "after-name-response.json", city));

            mvc.perform(put(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("key-only-request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "after-key-response.json", city));
            assertCity(city, "New city", "new-key");
        }

        @MongoData("city-mockmvc/validRequestUpdatesCity/mongo.json")
        @Test void validRequestUpdatesCity() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("update-valid.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "updated-response.json", city));
            assertThat(api.getEntity(baseUrl(), city).path("name").asText()).isEqualTo("Updated city");
        }

        @MongoData("city-mockmvc/keyIsTrimmedBeforeUpdate/mongo.json")
        @Test void keyIsTrimmedBeforeUpdate() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            assertThat(api.getEntity(baseUrl(), city).path("key").asText()).isEqualTo("updated-key");
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
        }

        @Test void missingBodyReturns400() throws Exception {
            mvc.perform(put(baseUrl() + "/missing").header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "update-missing-body-error.json"));
        }

        @Test void updateUnknownCityReturns404() throws Exception {
            mvc.perform(put(baseUrl() + "/missing").header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("update-valid.json")))
                    .andExpect(status().isNotFound())
                    .andDo(result -> assertJson(result, "update-missing-error.json"));
        }

        @Test void emptyObjectAndUnknownCityReturns404() throws Exception {
            mvc.perform(put(baseUrl() + "/missing").header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("empty-object.json")))
                    .andExpect(status().isNotFound())
                    .andDo(result -> assertJson(result, "update-missing-error.json"));
        }

        @Test void anonymousCannotUpdate() throws Exception {
            mvc.perform(put(baseUrl() + "/missing").contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("update-valid.json")))
                    .andExpect(status().isUnauthorized()).andDo(CityControllerMockMvcIT::assertUnauthorized);
        }
    }

    @Nested class Localize {
        @Test void localizeUnknownCityReturns404() throws Exception {
            mvc.perform(put(baseUrl() + "/missing/lang/be").header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("request.json")))
                    .andExpect(status().isNotFound())
                    .andDo(result -> assertJson(result, "error.json"));
        }

        @MongoData("city-mockmvc/repeatedLocalizationReplacesOnlyThatLanguage/mongo.json")
        @Test void repeatedLocalizationReplacesOnlyThatLanguage() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}/lang/pl", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("polish-request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(put(baseUrl() + "/{id}/lang/be", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("first-belarusian-request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(put(baseUrl() + "/{id}/lang/be", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("second-belarusian-request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
        }

        @MongoData("city-mockmvc/validLocaleUpdatesCity/mongo.json")
        @Test void validLocaleUpdatesCity() throws Exception {
            String city = "000000000000000000000001";
            assertThat(api.getEntity(baseUrl(), city).path("name").asText()).isEqualTo("Original city");
            mvc.perform(put(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("update-name.json")))
                    .andExpect(status().isOk());
            assertThat(api.getEntity(baseUrl(), city).path("name").asText()).isEqualTo("Pilot city");
            mvc.perform(put(baseUrl() + "/{id}/lang/be", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("localize-valid.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "updated-response.json", city));
            assertThat(api.getEntity(baseUrl(), city).path("localizedInfo").path("be").path("name").asText())
                    .isEqualTo("Пілотны горад");
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
        }

        @MongoData("city-mockmvc/regionLocaleIsStoredUnderLanguageOnly/mongo.json")
        @Test void regionLocaleIsStoredUnderLanguageOnly() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}/lang/be-BY", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
        }

        @MongoData("city-mockmvc/missingNameReturns400/mongo.json")
        @Test void missingNameReturns400() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}/lang/be", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("localize-no-name.json")))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "localize-missing-name-error.json", city));
        }

        @MongoData("city-mockmvc/emptyNameReturns400/mongo.json")
        @Test void emptyNameReturns400() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}/lang/be", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("request.json")))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "error.json", city));
            assertThat(api.getEntity(baseUrl(), city).path("localizedInfo").isEmpty()).isTrue();
        }

        @MongoData("city-mockmvc/localizeWhitespaceNamePassesNotEmptyValidation/mongo.json")
        @Test void localizeWhitespaceNamePassesNotEmptyValidation() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}/lang/be", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("request.json")))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "response.json", city));
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
        }

        @MongoData("city-mockmvc/unavailableLocaleReturns400/mongo.json")
        @Test void unavailableLocaleReturns400() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(put(baseUrl() + "/{id}/lang/zz-ZZ", city).header("X-Api-Key", API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content(fixture("localize-valid.json")))
                    .andExpect(status().isBadRequest())
                    .andDo(result -> assertJson(result, "localize-invalid-locale-error.json", city));
        }

        @Test void anonymousCannotLocalize() throws Exception {
            mvc.perform(put(baseUrl() + "/missing/lang/be").contentType(MediaType.APPLICATION_JSON)
                            .content(fixture("localize-valid.json")))
                    .andExpect(status().isUnauthorized()).andDo(CityControllerMockMvcIT::assertUnauthorized);
        }
    }

    @Nested class Delete {
        @MongoData("city-mockmvc/cachedCityReadAfterDeleteReturnsNotFound/mongo.json")
        @Test void cachedCityReadAfterDeleteReturnsNotFound() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "get-response.json", city));
            mvc.perform(delete(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "deleted-response.json", city));
            api.expectMissing(baseUrl(), city);
            mvc.perform(get(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isNotFound());
        }
        @MongoData("city-mockmvc/existingCityIsDeleted/mongo.json")
        @Test void existingCityIsDeleted() throws Exception {
            String city = "000000000000000000000001";
            mvc.perform(delete(baseUrl() + "/{id}", city).header("X-Api-Key", API_KEY))
                    .andExpect(status().isOk())
                    .andDo(result -> assertJson(result, "deleted-response.json", city));
            api.expectMissing(baseUrl(), city);
        }

        @Test void deleteUnknownCityReturns404() throws Exception {
            mvc.perform(delete(baseUrl() + "/missing").header("X-Api-Key", API_KEY))
                    .andExpect(status().isNotFound())
                    .andDo(result -> assertJson(result, "delete-missing-error.json"));
        }

        @Test void anonymousCannotDelete() throws Exception {
            mvc.perform(delete(baseUrl() + "/missing")).andExpect(status().isUnauthorized()).andDo(CityControllerMockMvcIT::assertUnauthorized);
        }
    }
}
