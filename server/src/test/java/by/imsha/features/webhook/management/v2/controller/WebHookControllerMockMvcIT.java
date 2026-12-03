package by.imsha.features.webhook.management.v2.controller;

import by.imsha.testing.mongo.MongoData;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.junit.jupiter.api.Test;

import static by.imsha.features.V2RouteSecurity.assertGuarded;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WebHookControllerMockMvcIT extends by.imsha.rest.WebHookControllerMockMvcIT {
    @Autowired
    private MongoTemplate mongo;

    @Override
    protected String baseUrl() {
        return "/api/v2/webhooks";
    }

    @Test
    void protectedPathsRequireAValidCredential() throws Exception {
        assertGuarded(mvc, GET, baseUrl());
        assertGuarded(mvc, POST, baseUrl() + "/city");
        assertGuarded(mvc, POST, baseUrl() + "/parish");
        assertGuarded(mvc, GET, baseUrl() + "/missing");
        assertGuarded(mvc, DELETE, baseUrl() + "/missing");
    }

    @MongoData("feature/webhook/management/v2/readsAndDeletesDocumentsWrittenWithTheLegacyBsonDiscriminator/mongo.json")
    @Test
    void readsAndDeletesDocumentsWrittenWithTheLegacyBsonDiscriminator() throws Exception {
        ObjectId id = new ObjectId("000000000000000000000001");
        var documents = mongo.getCollection("hook");

        String url = baseUrl() + "/" + id.toHexString();
        mvc.perform(get(url).header("X-Api-Key", "TEST_API_KEY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("legacy-city"));
        mvc.perform(delete(url).header("X-Api-Key", "TEST_API_KEY"))
                .andExpect(status().isOk());
        mvc.perform(get(url).header("X-Api-Key", "TEST_API_KEY"))
                .andExpect(status().isNotFound());
        assertThat(documents.countDocuments(new Document("_id", id))).isZero();
    }

    @Test
    void literalIdsRetainTheLegacyPublicReadExceptions() throws Exception {
        mvc.perform(get(baseUrl() + "/parish")).andExpect(status().isNotFound());
        mvc.perform(get(baseUrl() + "/mass")).andExpect(status().isNotFound());
    }
}
