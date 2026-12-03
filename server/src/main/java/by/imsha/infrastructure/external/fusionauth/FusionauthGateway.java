package by.imsha.infrastructure.external.fusionauth;

import api_specification.by.imsha.common.fusionauth.public_client.api.FusionauthPublicApiClient;
import api_specification.by.imsha.common.fusionauth.secured_client.api.FusionauthApiClient;
import by.imsha.properties.FusionauthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FusionauthGateway {
    private final FusionauthApiClient securedClient;
    private final FusionauthPublicApiClient publicClient;
    private final FusionauthProperties properties;
    private final by.imsha.infrastructure.external.fusionauth.confirmation.FusionauthMapper confirmationMapper;
    private final by.imsha.infrastructure.external.fusionauth.passwordless.FusionauthMapper passwordlessMapper;

    public void sendConfirmationCode(String code, String email) {
        securedClient.sendEmail(properties.getConfirmationCodeEmailTemplateId(), confirmationMapper.map(code, email));
    }

    public String startPasswordless(String applicationId, String loginId) {
        return securedClient.startPasswordlessLogin(passwordlessMapper.map(applicationId, loginId)).getBody().getCode();
    }

    public String finishPasswordless(String code) {
        return publicClient.authByCode(passwordlessMapper.map(code)).getBody().getToken();
    }

    public void sendPasswordlessCode(String code) {
        publicClient.sendCodeByEmail(passwordlessMapper.map(code));
    }
}
