package by.imsha.configuration.security;

import by.imsha.properties.FusionauthProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Configuration(proxyBeanMethods = false)
class FusionauthJwtConfiguration {
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter(FusionauthProperties fusionauth) {
        var scopes = new JwtGrantedAuthoritiesConverter();
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");

        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            var authorities = new ArrayList<GrantedAuthority>(scopes.convert(jwt));
            if (jwt.getClaim("applicationId") instanceof String applicationId
                    && (fusionauth.getApplicationId().equals(applicationId)
                        || fusionauth.getAllowedApplicationIds().contains(applicationId))
                    && jwt.getClaim("roles") instanceof List<?> names
                    && names.stream().allMatch(String.class::isInstance)) {
                roles.convert(jwt).stream()
                        .map(role -> new SimpleGrantedAuthority(role.getAuthority().toUpperCase(Locale.ROOT)))
                        .forEach(authorities::add);
            }
            return authorities;
        });
        return converter;
    }
}
