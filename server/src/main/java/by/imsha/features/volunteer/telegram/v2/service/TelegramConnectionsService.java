package by.imsha.features.volunteer.telegram.v2.service;

import api_specification.by.imsha.server.volunteer_telegram.v2.server.model.TelegramConnectionsResponse;
import by.imsha.domain.volunteer.service.TelegramConnectionDomainService;
import by.imsha.features.volunteer.telegram.v2.mapper.TelegramConnectionsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static by.imsha.features.volunteer.telegram.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("telegramConnectionsService" + COMPONENT_VERSION)
@RequiredArgsConstructor
public class TelegramConnectionsService {
    private final TelegramConnectionDomainService domain;
    private final TelegramConnectionsMapper mapper;

    public TelegramConnectionsResponse getTelegramConnections() {
        return mapper.toResponse(domain.getTelegramConnections());
    }
}
