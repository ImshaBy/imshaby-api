package by.imsha.features.auth.passwordless;

import by.imsha.features.auth.passwordless.PasswordlessApiException;
import by.imsha.infrastructure.external.fusionauth.FusionauthGateway;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Обработчик запроса на аутентификацию по коду
 */
@Component
@RequiredArgsConstructor
@Validated
public class LoginHandler {

    private final FusionauthGateway fusionauthGateway;

    public String handle(@Valid @NotNull(message = "Входные параметры обязательны для заполнения")
                         Input input) {
        try {

            return fusionauthGateway.finishPasswordless(input.getCode());
        } catch (Exception exception) {
            throw new PasswordlessApiException("Ошибка при получении токена через Passwordless API", true, exception);
        }
    }

    @Builder
    @Value
    public static class Input {
        /**
         * Уникальный код, отправленный пользователю по email, необходимый для завершения входа в систему
         */
        @NotBlank(message = "Уникальный код, отправленный пользователю по email не должен быть пустым")
        String code;
        /**
         * TODO Вопрос на развитие: возможно захотим валидировать секрет в запросе кода и ответе на login
         */
        String stateSecret;
    }
}
