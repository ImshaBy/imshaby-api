package by.imsha.features.volunteer.telegram.v2.controller;

import by.imsha.Application;
import by.imsha.infrastructure.persistence.volunteer.service.TelegramConnectionPersistenceService;
import by.imsha.testing.mongo.MongoData;
import by.imsha.utils.DateTimeProvider;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import static by.imsha.features.V2RouteSecurity.assertGuarded;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(classes = Application.class, properties = "fusionauth.allowed-application-ids=backoffice-app")
@AutoConfigureMockMvc
@ActiveProfiles({"test", "qa"})
@Execution(ExecutionMode.SAME_THREAD)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TelegramConnectionsControllerMockMvcIT {
    private static final String PATH = "/api/v2/volunteers/telegram-connections";
    private static final String FIXTURES = "feature/volunteer/telegram/v2/";
    private static final String BOT_DATABASE = "imshaby-bot";
    private static final String JWKS_PATH = "/.well-known/jwks.json";
    private static final RSAKey SIGNING_KEY = signingKey();

    @Container
    private static final GenericContainer<?> MONGO = new GenericContainer<>("mongo:7.0").withExposedPorts(27017);

    private static final WireMockServer IDENTITY = new WireMockServer(options().dynamicPort());

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        IDENTITY.start();
        registry.add("spring.mongodb.uri", () -> "mongodb://" + MONGO.getHost() + ":"
                + MONGO.getMappedPort(27017) + "/imshaby_telegram_connections_v2");
        registry.add("fusionauth.url", IDENTITY::baseUrl);
        registry.add("fusionauthPublic.url", IDENTITY::baseUrl);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> IDENTITY.baseUrl() + JWKS_PATH);
    }

    @AfterAll
    static void stopStub() {
        IDENTITY.stop();
    }

    @Autowired MockMvc mvc;
    @Autowired MongoTemplate mongo;
    @Autowired CacheManager caches;
    @MockitoSpyBean TelegramConnectionPersistenceService persistence;
    @MockitoSpyBean DateTimeProvider dateTimeProvider;

    @BeforeEach
    void isolate() {
        mongo.getMongoDatabaseFactory().getMongoDatabase(BOT_DATABASE)
                .getCollection("users").deleteMany(new Document());
        caches.getCacheNames().forEach(name -> caches.getCache(name).clear());
        IDENTITY.resetAll();
        IDENTITY.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo(JWKS_PATH))
                .willReturn(okJson(new JWKSet(SIGNING_KEY.toPublicJWK()).toString())));
    }

    @Test
    @MongoData(databases = @MongoData.Database(name = BOT_DATABASE,
            fixtures = FIXTURES + "returnsNormalizedConnectedEmails/mongo.json"))
    void returnsNormalizedConnectedEmails() throws Exception {
        mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token("backoffice-app", List.of("Admin"))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(fixture("returnsNormalizedConnectedEmails"), JsonCompareMode.STRICT));
    }

    @Test
    @MongoData(value = FIXTURES + "readsUsersOnlyFromBotDatabase/mongo-api.json",
            databases = @MongoData.Database(name = BOT_DATABASE,
                    fixtures = FIXTURES + "readsUsersOnlyFromBotDatabase/mongo-bot.json"))
    void readsUsersOnlyFromBotDatabase() throws Exception {
        mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token("backoffice-app", List.of("Admin"))))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(fixture("readsUsersOnlyFromBotDatabase"), JsonCompareMode.STRICT));
    }

    @Test
    @MongoData(FIXTURES + "returnsEmptyWhenOnlyApiDatabaseHasUsers/mongo.json")
    void returnsEmptyWhenOnlyApiDatabaseHasUsers() throws Exception {
        mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token("backoffice-app", List.of("Admin"))))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(fixture("returnsEmptyWhenOnlyApiDatabaseHasUsers"), JsonCompareMode.STRICT));
    }

    @Test
    void cachesTheResultAcrossAdministrators() throws Exception {
        for (String token : List.of(token("backoffice-app", List.of("Admin")), token("test-application-id", List.of("admin")))) {
            mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(content().json(fixture("cachesTheResultAcrossAdministrators"), JsonCompareMode.STRICT));
        }

        verify(persistence, times(1)).findConnectedEmails();
    }

    @Test
    void requiresValidBearerCredentials() throws Exception {
        assertGuarded(mvc, GET, PATH);
        Instant now = Instant.now();
        String expired = signedToken("backoffice-app", List.of("Admin"), SIGNING_KEY, now.minus(5, ChronoUnit.MINUTES));
        String forged = signedToken("backoffice-app", List.of("Admin"), signingKey(), now.plus(5, ChronoUnit.MINUTES));
        for (String token : List.of(expired, forged)) {
            mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")))
                    .andExpect(content().string(""));
        }
        verifyNoInteractions(persistence);
    }

    @Test
    void deniesNonAdminsOtherApplicationsAndApiKeys() throws Exception {
        for (String token : List.of(token("backoffice-app", List.of("Volunteer")),
                token("unlisted-application", List.of("Admin")),
                token("backoffice-app", "Admin"),
                token("backoffice-app", List.of("Admin", 1)))) {
            mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(""));
        }
        for (String key : List.of("TEST_API_KEY", "TEST_INTERNAL_API_KEY")) {
            mvc.perform(get(PATH).header("X-Api-Key", key))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(""));
        }
        verifyNoInteractions(persistence);
    }

    @Test
    void jwtRolesCannotGrantInternalApiKeyAccess() throws Exception {
        String jwt = token("backoffice-app", List.of("Admin", "Internal", "INTERNAL_API_KEY"));

        for (String path : List.of("/api/cache/clear", "/api/v2/cache/clear")) {
            mvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isInternalServerError());
        }
    }

    @Test
    void returnsStandardServerErrorAndDoesNotCacheIt() throws Exception {
        String adminToken = token("backoffice-app", List.of("Admin"));
        doReturn(ZonedDateTime.parse("2023-07-16T16:43:01+03:00")).when(dateTimeProvider).nowZoned();
        doThrow(new DataAccessResourceFailureException("MongoDB unavailable"))
                .doCallRealMethod().when(persistence).findConnectedEmails();

        mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(fixture("returnsStandardServerErrorAndDoesNotCacheIt"), JsonCompareMode.STRICT));
        mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().json(fixture("cachesTheResultAcrossAdministrators"), JsonCompareMode.STRICT));
    }

    private static RSAKey signingKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("fusionauth-test-key").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not generate test JWT key", e);
        }
    }

    private String token(String applicationId, Object roles) throws JOSEException {
        return signedToken(applicationId, roles, SIGNING_KEY, Instant.now().plus(5, ChronoUnit.MINUTES));
    }

    private String signedToken(String applicationId, Object roles, RSAKey key, Instant expiresAt) throws JOSEException {
        var claims = new JWTClaimsSet.Builder()
                .subject("test-user")
                .issuer("fusionauth-test")
                .audience(applicationId)
                .expirationTime(Date.from(expiresAt))
                .claim("applicationId", applicationId)
                .claim("roles", roles)
                .build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private String fixture(String scenario) throws Exception {
        return new ClassPathResource(FIXTURES + scenario + "/response.json")
                .getContentAsString(StandardCharsets.UTF_8);
    }
}
