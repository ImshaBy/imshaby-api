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

@Component
@RequiredArgsConstructor
@Validated
public class StartHandler {

    private final FusionauthGateway fusionauthGateway;
    private final CodeSender defaultCodeSender;

    public void handle(@Valid @NotNull(message = "Входные параметры обязательны для заполнения") final Input input) {
        handle(input, defaultCodeSender);
    }

    public String generate(@Valid @NotNull(message = "Входные параметры обязательны для заполнения") final Input input) {
        var sender = new InterceptingCodeSender();
        handle(input, sender);
        return sender.getCode();
    }

    private void handle(Input input, CodeSender codeSender) {
        try {
            codeSender.send(input.getLoginId(), fusionauthGateway.startPasswordless(input.getApplicationId(), input.getLoginId()));
        } catch (PasswordlessApiException passwordlessApiException) {
            throw passwordlessApiException;
        } catch (Exception exception) {
            throw new PasswordlessApiException("Ошибка инициализации процесса беспарольного входа",
                    false, exception);
        }
    }

    @Builder
    @Value
    public static class Input {
        /**
         * Уникальный идентификатор приложения, в которое запрашиваем вход
         */
        @NotBlank(message = "Идентификатор приложения не должен быть пустым")
        String applicationId;
        /**
         * Идентификатор пользователя для логина. Может быть либо email либо username.
         */
        @NotBlank(message = "Идентификатор пользователя (email) не должен быть пустым")
        String loginId;
        /**
         * TODO Вопрос на развитие: возможно захотим валидировать секрет в запросе кода и ответе на login
         */
        String stateSecret;
    }
}
