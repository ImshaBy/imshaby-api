package by.imsha.rest.passwordless.controller;

import by.imsha.features.auth.passwordless.LoginHandler;
import by.imsha.features.auth.passwordless.StartHandler;
import by.imsha.rest.passwordless.mapper.PasswordlessAdapterMapper;
import api_specification.by.imsha.server.passwordless.adapter.server.api.PasswordlessAdapterApiController;
import api_specification.by.imsha.server.passwordless.adapter.server.model.FinishPasswordlessLoginRequest;
import api_specification.by.imsha.server.passwordless.adapter.server.model.FinishPasswordlessLoginResponse;
import api_specification.by.imsha.server.passwordless.adapter.server.model.GeneratePasswordlessLoginCodeRequest;
import api_specification.by.imsha.server.passwordless.adapter.server.model.GeneratePasswordlessLoginCodeResponse;
import api_specification.by.imsha.server.passwordless.adapter.server.model.StartPasswordlessLoginRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.request.NativeWebRequest;

import static by.imsha.configuration.security.filter.ApiKeyAuthenticationFilter.INTERNAL_API_KEY_AUTHORITY;

/**
 * Контроллер-адаптер, для использования Passwordless API
 */
@Controller
@Slf4j
public class PasswordlessApiAdapterController extends PasswordlessAdapterApiController {

    private final StartHandler startHandler;
    private final LoginHandler loginHandler;
    private final PasswordlessAdapterMapper passwordlessAdapterMapper;

    public PasswordlessApiAdapterController(NativeWebRequest request, StartHandler startHandler, LoginHandler loginHandler, PasswordlessAdapterMapper passwordlessAdapterMapper) {
        super(request);
        this.startHandler = startHandler;
        this.loginHandler = loginHandler;
        this.passwordlessAdapterMapper = passwordlessAdapterMapper;
    }

    @Override
    public ResponseEntity<Void> startPasswordlessLogin(StartPasswordlessLoginRequest startPasswordlessLoginRequest) {

        startHandler.handle(
                passwordlessAdapterMapper.map(startPasswordlessLoginRequest)
        );

        return ResponseEntity.ok(null);
    }

    @Secured(INTERNAL_API_KEY_AUTHORITY)
    @Override
    public ResponseEntity<GeneratePasswordlessLoginCodeResponse> generatePasswordlessLoginCode(GeneratePasswordlessLoginCodeRequest generatePasswordlessLoginCodeRequest) {

        String code = startHandler.generate(passwordlessAdapterMapper.map(generatePasswordlessLoginCodeRequest));

        return ResponseEntity.ok(
                passwordlessAdapterMapper.mapToGenerateResponse(code)
        );
    }

    @Override
    public ResponseEntity<FinishPasswordlessLoginResponse> finishPasswordlessLogin(FinishPasswordlessLoginRequest finishPasswordlessLoginRequest) {

        final String token = loginHandler.handle(
                passwordlessAdapterMapper.map(finishPasswordlessLoginRequest)
        );

        return ResponseEntity.ok(
                passwordlessAdapterMapper.mapToFinishResponse(token)
        );
    }

}
