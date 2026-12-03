package by.imsha.features.cors.management.v2.controller;

import by.imsha.testing.mongo.MongoData;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static by.imsha.features.V2RouteSecurity.assertGuarded;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CorsControllerMockMvcIT extends by.imsha.rest.CorsControllerMockMvcIT {
    @Autowired
    private MongoTemplate mongo;

    @Override
    protected String baseUrl() {
        return "/api/v2/cors";
    }

    @Test
    void protectedPathsRequireAValidCredential() throws Exception {
        assertGuarded(mvc, GET, baseUrl());
        assertGuarded(mvc, POST, baseUrl());
        assertGuarded(mvc, GET, baseUrl() + "/missing");
        assertGuarded(mvc, PUT, baseUrl() + "/missing");
        assertGuarded(mvc, DELETE, baseUrl() + "/missing");
    }

    @MongoData("feature/cors/management/v2/readsAndDeletesDocumentsWrittenWithTheLegacyBsonDiscriminator/mongo-{invocation}.json")
    @ParameterizedTest
    @ValueSource(strings = {"000000000000000000000001", "legacy-origin"})
    void readsAndDeletesDocumentsWrittenWithTheLegacyBsonDiscriminator(String id) throws Exception {
        var documents = mongo.getCollection("cors");
        var storedId = new Document("_id", ObjectId.isValid(id) ? new ObjectId(id) : id);
        assertThat(documents.countDocuments(storedId)).isEqualTo(1);

        String url = baseUrl() + "/" + id;
        mvc.perform(get(url).header("X-Api-Key", "TEST_API_KEY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origin").value("https://legacy.example.org"));
        mvc.perform(delete(url).header("X-Api-Key", "TEST_API_KEY"))
                .andExpect(status().isOk());
        mvc.perform(get(url).header("X-Api-Key", "TEST_API_KEY"))
                .andExpect(status().isNotFound());
        assertThat(documents.countDocuments(storedId)).isZero();
    }
}
