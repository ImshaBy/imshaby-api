package by.imsha.features.auth.confirmation;

import by.imsha.features.auth.confirmation.AuthException;
import by.imsha.infrastructure.external.fusionauth.FusionauthGateway;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@RequiredArgsConstructor
@Validated
public class RequestCodeHandler {

    private final FusionauthGateway fusionauthGateway;
    private final ConfirmationCodeGenerator confirmationCodeGenerator;

    public void handle(@Valid @NotNull(message = "Входные параметры обязательны для заполнения")
                       Input input) {

        try {
            String confirmationCode = confirmationCodeGenerator.generate(input.getEmail());

            fusionauthGateway.sendConfirmationCode(confirmationCode, input.getEmail());
        } catch (Exception exception) {
            throw new AuthException("Ошибка отправки кода подтверждения на email", exception);
        }
    }

    @Builder
    @Value
    public static class Input {

        /**
         * email пользователя
         */
        @NotBlank(message = "Адрес электронной почты пользователя")
        String email;
    }
}
