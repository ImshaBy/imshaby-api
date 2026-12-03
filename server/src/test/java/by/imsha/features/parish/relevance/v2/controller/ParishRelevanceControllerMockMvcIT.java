package by.imsha.features.parish.relevance.v2.controller;

import by.imsha.Application;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static by.imsha.features.V2RouteSecurity.assertGuarded;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

@Testcontainers
@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@ActiveProfiles({"test", "qa"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ParishRelevanceControllerMockMvcIT {
    @Container
    private static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:7.0").withExposedPorts(27017);

    private static final WireMockServer IDENTITY = new WireMockServer(options().dynamicPort());

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        IDENTITY.start();
        registry.add("spring.mongodb.uri", () -> "mongodb://" + MONGO.getHost() + ":"
                + MONGO.getMappedPort(27017) + "/imshaby_parish_relevance_v2");
        registry.add("fusionauth.url", IDENTITY::baseUrl);
        registry.add("fusionauthPublic.url", IDENTITY::baseUrl);
    }

    @AfterAll
    static void stopStub() {
        IDENTITY.stop();
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void relevancePathsRequireAValidCredential() throws Exception {
        assertGuarded(mvc, GET, "/api/v2/parishes/expired");
        assertGuarded(mvc, GET, "/api/v2/parishes/week/expired");
        assertGuarded(mvc, POST, "/api/v2/parishes/missing/confirm-relevance");
    }
}
