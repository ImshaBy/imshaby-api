package by.imsha.features.parish.management.v2.controller;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static by.imsha.features.V2RouteSecurity.assertGuarded;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ParishControllerMockMvcIT extends by.imsha.rest.ParishControllerMockMvcIT {
    @Override
    protected String baseUrl() {
        return "/api/v2/parishes";
    }

    @Test
    void protectedPathsRequireAValidCredential() throws Exception {
        assertGuarded(mvc, GET, baseUrl());
        assertGuarded(mvc, POST, baseUrl());
        assertGuarded(mvc, GET, baseUrl() + "/missing");
        assertGuarded(mvc, PUT, baseUrl() + "/missing");
        assertGuarded(mvc, DELETE, baseUrl() + "/missing");
        assertGuarded(mvc, PUT, baseUrl() + "/missing/lang/be");
        assertGuarded(mvc, PUT, baseUrl() + "/missing/state");
    }

    @Test
    void generatedCreatePreservesMissingAndExplicitNullLocalizedInfo() throws Exception {
        mvc.perform(post(baseUrl()).header("X-Api-Key", "TEST_API_KEY")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("default-request.json")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.localizedInfo").isEmpty())
                .andExpect(jsonPath("$.updatePeriodInDays").value(14))
                .andExpect(jsonPath("$.gps.latitude").value(53.9))
                .andExpect(jsonPath("$.gps.longitude").value(27.56))
                .andExpect(jsonPath("$.gps.latitudeAsString").isString())
                .andExpect(jsonPath("$.gps.longitudeAsString").isString());

        mvc.perform(post(baseUrl()).header("X-Api-Key", "TEST_API_KEY")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("null-request.json")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.localizedInfo").hasJsonPath())
                .andExpect(jsonPath("$.localizedInfo").value(nullValue()));
    }

    @Test
    void removedReadOperationsAreAbsentFromOpenApi() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v2/parishes/{parishId}/state'].get").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.paths['/api/v2/parishes/{parishId}/state'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v2/parishes/user/{userId}']").doesNotHaveJsonPath());
    }

    private String fixture(String name) throws IOException {
        return new ClassPathResource(
                "feature/parish/management/v2/generatedCreatePreservesMissingAndExplicitNullLocalizedInfo/" + name)
                .getContentAsString(StandardCharsets.UTF_8);
    }
}
