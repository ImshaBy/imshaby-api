package by.imsha.features.cache.management.v2.controller;

import api_specification.by.imsha.server.cache_management.v2.server.api.CacheManagementApiController;
import by.imsha.features.cache.management.v2.service.CacheManagementService;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.request.NativeWebRequest;

import static by.imsha.configuration.security.filter.ApiKeyAuthenticationFilter.INTERNAL_API_KEY_AUTHORITY;
import static by.imsha.features.cache.management.v2.FeatureMetadata.COMPONENT_VERSION;

@SecurityScheme(name = "InternalApiKey", type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER, paramName = "X-Api-Key")
@Controller("cacheController" + COMPONENT_VERSION)
public class CacheController extends CacheManagementApiController {
    private final CacheManagementService service;

    public CacheController(NativeWebRequest request, CacheManagementService service) {
        super(request);
        this.service = service;
    }

    @Override
    @Secured(INTERNAL_API_KEY_AUTHORITY)
    public ResponseEntity<Void> clearCache() {
        service.clearCache();
        return ResponseEntity.ok().build();
    }
}
