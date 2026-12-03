package by.imsha.infrastructure.persistence.cors.service;

import by.imsha.infrastructure.persistence.cors.entity.Cors;
import by.imsha.infrastructure.persistence.cors.repository.CorsConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CorsPersistenceService {
    private final CorsConfigRepository repository;

    public Cors save(Cors cors) {
        return repository.save(cors);
    }

    public Optional<Cors> findById(String id) {
        return repository.findById(id);
    }

    public Page<Cors> findAll(int page, int size) {
        return repository.findAll(PageRequest.of(page, size));
    }

    public List<Cors> findAll() {
        return repository.findAll();
    }

    public void deleteById(String id) {
        repository.deleteById(id);
    }
}
