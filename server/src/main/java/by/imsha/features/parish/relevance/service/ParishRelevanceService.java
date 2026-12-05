package by.imsha.features.parish.relevance.service;

import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.UpdateEntitiesInfo;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.infrastructure.persistence.parish.projection.ParishExpirationInfo;
import by.imsha.domain.parish.service.ParishDomainService;
import by.imsha.utils.DateTimeProvider;
import java.util.Collections;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ParishRelevanceService {

    private final ParishDomainService parishService;
    private final DateTimeProvider dateTimeProvider;

    public ParishExpirationInfo getParishExpirationInfo() {
        return this.parishService.getParishExpirationInfo();
    }

    public UpdateEntitiesInfo confirmRelevance(String parishId) {
        Parish parish = parishService.getParishForUpdate(parishId).orElseThrow(ResourceNotFoundException::new);
        parish.setLastConfirmRelevance(dateTimeProvider.nowSystemDefaultZone());
        parishService.updateParish(parish);

        return new UpdateEntitiesInfo(Collections.singletonList(parish.getId()),
                UpdateEntitiesInfo.STATUS.UPDATED);
    }
}
