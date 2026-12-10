package by.imsha.features.volunteer.telegram.v2.controller;

import api_specification.by.imsha.server.volunteer_telegram.v2.server.api.TelegramConnectionsApiController;
import api_specification.by.imsha.server.volunteer_telegram.v2.server.model.TelegramConnectionsResponse;
import by.imsha.features.volunteer.telegram.v2.service.TelegramConnectionsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.NativeWebRequest;

import static by.imsha.features.volunteer.telegram.v2.FeatureMetadata.COMPONENT_VERSION;

@Controller("telegramConnectionsController" + COMPONENT_VERSION)
public class TelegramConnectionsController extends TelegramConnectionsApiController {
    private final TelegramConnectionsService service;

    public TelegramConnectionsController(NativeWebRequest request, TelegramConnectionsService service) {
        super(request);
        this.service = service;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TelegramConnectionsResponse> getTelegramConnections() {
        return ResponseEntity.ok(service.getTelegramConnections());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public void propagateAccessDenied(AccessDeniedException exception) {
        // Let Spring Security render the denial instead of the legacy MVC catch-all.
        throw exception;
    }
}
