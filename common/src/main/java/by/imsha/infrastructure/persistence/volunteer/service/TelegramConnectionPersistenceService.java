package by.imsha.infrastructure.persistence.volunteer.service;

import by.imsha.infrastructure.persistence.volunteer.repository.TelegramUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TelegramConnectionPersistenceService {
    private final TelegramUserRepository repository;

    public List<String> findConnectedEmails() {
        return repository.findConnectedEmails();
    }
}
