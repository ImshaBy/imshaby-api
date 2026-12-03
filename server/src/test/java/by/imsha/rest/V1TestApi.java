package by.imsha.rest;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

final class V1TestApi {
    static final String PARISHES = "/api/parish";
    static final String MASSES = "/api/mass";
    private static final String KEY = "TEST_API_KEY";

    private final MockMvc mvc;
    private final ObjectMapper json;

    V1TestApi(MockMvc mvc, ObjectMapper json) {
        this.mvc = mvc;
        this.json = json;
    }

    JsonNode getEntity(String path, String id) throws Exception {
        return body(mvc.perform(get(path + "/" + id).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn());
    }

    void expectMissing(String path, String id) throws Exception {
        mvc.perform(get(path + "/" + id).header("X-Api-Key", KEY)).andExpect(status().isNotFound());
    }

    JsonNode filtered(String path) throws Exception {
        JsonNode result = body(mvc.perform(get(path).header("X-Api-Key", KEY)
                        .param("filter", "id!=000000000000000000000000").param("limit", "100"))
                .andExpect(status().isOk()).andReturn());
        assertThat(result.isArray()).isTrue();
        return result;
    }

    void assertEmptyPage(String path) throws Exception {
        JsonNode result = page(path);
        assertThat(result.path("content").size()).isZero();
        JsonNode total = result.required("totalElements");
        assertThat(total.isIntegralNumber()).isTrue();
        assertThat(total.asLong()).isZero();
    }

    JsonNode page(String path) throws Exception {
        JsonNode result = body(mvc.perform(get(path).header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andReturn());
        assertThat(result.path("content").isArray()).isTrue();
        return result;
    }

    private JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
