package by.imsha.features.mass.map;

import by.imsha.domain.parish.service.ParishDomainService;
import by.imsha.rest.dto.MassCoordinatesResponse.UnapprovedParish;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UnapprovedParishesService {
    private final ParishDomainService parishes;
    private final MassCoordinatesMapper mapper;

    @Cacheable(cacheNames = "unapprovedParishes", key = "#locale", sync = true)
    public List<UnapprovedParish> get(String locale) {
        return mapper.mapUnapprovedParishes(parishes.findAllNotApprovedAndNotDisabled(), locale);
    }
}
