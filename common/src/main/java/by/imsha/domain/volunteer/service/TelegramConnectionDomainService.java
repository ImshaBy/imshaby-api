package by.imsha.domain.volunteer.service;

import by.imsha.infrastructure.persistence.volunteer.service.TelegramConnectionPersistenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TelegramConnectionDomainService {
    private final TelegramConnectionPersistenceService persistence;

    @Cacheable(cacheNames = "telegramConnectedEmails", sync = true)
    public TelegramConnections getTelegramConnections() {
        return new TelegramConnections(persistence.findConnectedEmails());
    }

    public record TelegramConnections(List<String> emails) {}
}
