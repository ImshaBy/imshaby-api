package by.imsha.configuration;

import by.imsha.infrastructure.external.fusionauth.FusionauthGateway;
import by.imsha.features.auth.passwordless.CodeSender;
import by.imsha.infrastructure.external.fusionauth.passwordless.EmailCodeSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PasswordlessConfig {

    @Bean
    @ConditionalOnMissingBean
    public CodeSender codeSender(FusionauthGateway fusionauthGateway) {
        return new EmailCodeSender(fusionauthGateway);
    }
}
