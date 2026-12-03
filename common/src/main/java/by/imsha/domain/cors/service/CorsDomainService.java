package by.imsha.domain.cors.service;

import by.imsha.infrastructure.persistence.cors.entity.Cors;
import by.imsha.infrastructure.persistence.cors.service.CorsPersistenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class CorsDomainService {

    private final CorsPersistenceService persistence;

    @Caching(evict = {
            @CacheEvict(cacheNames = "corsConfiguration", allEntries = true)
    })
    public Cors create(final @Valid Cors cors) {
        return persistence.save(cors);
    }

    public Optional<Cors> get(String id) {
        return persistence.findById(id);
    }

    public Page<Cors> getAll(Integer page, Integer size) {
        return persistence.findAll(page, size);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "corsConfiguration", allEntries = true)
    })
    public Cors update(@Valid Cors cors) {
        return persistence.save(cors);
    }
    @Caching(evict = {
            @CacheEvict(cacheNames = "corsConfiguration", allEntries = true)
    })
    public void remove(String id) {
        persistence.deleteById(id);
    }

    @Cacheable("corsConfiguration")
    public Set<String> getLowerCaseOrigins() {
        return persistence.findAll().stream()
                .map(cors -> cors.getOrigin().toLowerCase())
                .collect(Collectors.toSet());
    }
}