package by.imsha.configuration;

import by.imsha.domain.cors.service.CorsDomainService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class DynamicCorsConfiguration extends CorsConfiguration {

    @Autowired
    private CorsDomainService corsConfigService;

    @Override
    public String checkOrigin(String requestOrigin) {
        if (!StringUtils.hasText(requestOrigin)) {
            return null;
        }
        String lowerCaseRequestOrigin = requestOrigin.toLowerCase();

        Set<String> allowedOrigins = corsConfigService.getLowerCaseOrigins();

        List<String> staticOrigins = getAllowedOrigins();
        if (!ObjectUtils.isEmpty(staticOrigins)) {
            Set<String> staticSet = staticOrigins.stream()
                    .map(String::toLowerCase)
                    .collect(Collectors.toSet());
            if (ObjectUtils.isEmpty(allowedOrigins)) {
                allowedOrigins = staticSet;
            } else {
                allowedOrigins.addAll(staticSet);
            }
        }

        if (ObjectUtils.isEmpty(allowedOrigins)) {
            return null;
        }
        if (allowedOrigins.contains(ALL)) {
            validateAllowCredentials();
            return ALL;
        }
        if (allowedOrigins.contains(lowerCaseRequestOrigin)) {
            return requestOrigin;
        }
        return null;
    }
}