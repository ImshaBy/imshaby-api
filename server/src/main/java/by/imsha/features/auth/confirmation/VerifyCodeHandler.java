package by.imsha.features.auth.confirmation;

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
public class VerifyCodeHandler {

    private final ConfirmationCodeGenerator confirmationCodeGenerator;

    public boolean handle(@Valid @NotNull(message = "Входные параметры обязательны для заполнения")
                          Input input) {

        return confirmationCodeGenerator.getCode(input.getEmail()).filter(input.getConfirmationCode()::equals).isPresent();
    }

    @Builder
    @Value
    public static class Input {

        /**
         * email пользователя
         */
        @NotBlank(message = "Адрес электронной почты пользователя должен быть заполнен")
        String email;

        /**
         * Код подтверждения
         */
        @NotBlank(message = "Код подтверждения должен быть заполнен")
        String confirmationCode;
    }
}
