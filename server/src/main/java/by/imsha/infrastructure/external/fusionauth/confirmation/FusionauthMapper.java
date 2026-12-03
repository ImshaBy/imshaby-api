package by.imsha.infrastructure.external.fusionauth.confirmation;

import api_specification.by.imsha.common.fusionauth.secured_client.model.Address;
import api_specification.by.imsha.common.fusionauth.secured_client.model.SendConfirmationCode;
import api_specification.by.imsha.common.fusionauth.secured_client.model.SendEmailRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;

@Mapper(componentModel = "spring", implementationName = "FusionauthMapper_auth")
public interface FusionauthMapper {

    @Mapping(target = "requestData", source = "confirmationCode", qualifiedByName = "mapToSendConfirmationCode")
    @Mapping(target = "toAddresses", source = "email")
    SendEmailRequest map(String confirmationCode, String email);

    @Named("mapToSendConfirmationCode")
    @Mapping(target = "type", ignore = true)
    SendConfirmationCode mapToSendConfirmationCode(String confirmationCode);

    default List<Address> mapToAddresses(String email) {

        return List.of(
                Address.builder()
                        .address(email)
                        .build()
        );
    }
}
