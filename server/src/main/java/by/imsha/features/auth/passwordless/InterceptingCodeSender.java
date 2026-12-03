package by.imsha.features.auth.passwordless;

import lombok.Getter;

/**
 * Перехватчик кода, сохраняет значение, вместо отправки
 */
final class InterceptingCodeSender implements CodeSender {

    @Getter
    private String code;

    @Override
    public void send(String userIdentifier, String code) {
        this.code = code;
    }
}
