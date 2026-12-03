package by.imsha.infrastructure.external.fusionauth.passwordless;

import by.imsha.features.auth.passwordless.CodeSender;
import by.imsha.infrastructure.external.fusionauth.FusionauthGateway;

import by.imsha.features.auth.passwordless.PasswordlessApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;

@RequiredArgsConstructor
@Validated
public class EmailCodeSender implements CodeSender {

    private final FusionauthGateway fusionauthGateway;

    /**
     * Отправить код пользователю
     *
     * @param userIdentifier идентификатор пользователя (не используется, но может быть использован для реализации отправки через Telegram например)
     * @param code           отправляемый код
     */
    public void send(final String userIdentifier, final String code) {
        try {
            fusionauthGateway.sendPasswordlessCode(code);
        } catch (PasswordlessApiException passwordlessApiException) {
            throw passwordlessApiException;
        } catch (Exception exception) {
            throw new PasswordlessApiException("Ошибка при отправке кода",
                    false, exception);
        }
    }
}
