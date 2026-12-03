package by.imsha.infrastructure.external.fusionauth.passwordless;

import api_specification.by.imsha.common.fusionauth.public_client.model.SendCodeByEmailRequest;
import api_specification.by.imsha.common.fusionauth.secured_client.model.StartPasswordlessLoginRequest;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring", implementationName = "FusionauthMapper_passwordless")
public interface FusionauthMapper {

    StartPasswordlessLoginRequest map(String applicationId, String loginId);

    SendCodeByEmailRequest map(String code);
}
