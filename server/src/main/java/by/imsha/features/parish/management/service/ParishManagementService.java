package by.imsha.features.parish.management.service;

import by.imsha.domain.LocalizedParish;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.CascadeUpdateEntityInfo;
import by.imsha.domain.dto.LocalizedParishInfo;
import by.imsha.domain.dto.ParishInfo;
import by.imsha.domain.dto.ParishStateInfo;
import by.imsha.domain.dto.UpdateEntityInfo;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.domain.mass.service.MassDomainService;
import by.imsha.domain.parish.service.ParishDomainService;
import by.imsha.utils.DateTimeProvider;
import lombok.extern.slf4j.Slf4j;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ParishManagementService {

    private final ParishDomainService parishService;
    private final MassDomainService masses;
    private final DateTimeProvider dateTimeProvider;

    public Parish createParish(Parish parish) {
        parish.setState(Parish.State.INITIAL);
        parish.setLastConfirmRelevance(dateTimeProvider.nowSystemDefaultZone());

        return parishService.createParish(parish);
    }

    public Parish retrieveParish(String parishId) {
        return parishService.getParish(parishId)

                .orElseThrow(ResourceNotFoundException::new);
    }

    public UpdateEntityInfo updateParish(String id, ParishInfo parishInfo) {
        final Parish parishToUpdate = this.parishService.getParishForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);

        final Parish updatedParish = this.parishService.updateParish(parishInfo, parishToUpdate);

        return new UpdateEntityInfo(updatedParish.getId(), UpdateEntityInfo.STATUS.UPDATED);
    }

    public ParishStateInfo getParishState(String parishId) {
        final Parish parish = this.parishService.getParish(parishId)
                .orElseThrow(ResourceNotFoundException::new);

        return ParishStateInfo.builder()
                .state(parish.getState())
                .build();
    }

    public UpdateEntityInfo updateParishState(String parishId, ParishStateInfo parishStateInfo) {
        final Parish parish = this.parishService.getParishForUpdate(parishId)
                .orElseThrow(ResourceNotFoundException::new);

        parish.setState(parishStateInfo.getState());

        final Parish updatedParish = parishService.updateParish(parish);
        return new UpdateEntityInfo(updatedParish.getId(), UpdateEntityInfo.STATUS.UPDATED);
    }

    public UpdateEntityInfo createLocalizedParish(String id, Locale locale, LocalizedParishInfo localizedParishInfo) {
        final Parish parishToUpdate = this.parishService.getParishForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);

        final LocalizedParish localizedParish = new LocalizedParish(locale.getLanguage(), id);
        localizedParish.setName(localizedParishInfo.getName());
        localizedParish.setAddress(localizedParishInfo.getAddress());
        localizedParish.setShortName(localizedParishInfo.getShortName());

        final Parish updatedParish = this.parishService.updateLocalizedParishInfo(localizedParish, parishToUpdate);

        return new UpdateEntityInfo(updatedParish.getId(), UpdateEntityInfo.STATUS.UPDATED);
    }

    public UpdateEntityInfo removeParish(String id, Boolean cascade) {
        if (!this.parishService.getParish(id).isPresent()) {
            throw new ResourceNotFoundException();
        }

        final UpdateEntityInfo updateEntityInfo;

        if (cascade != null && cascade) {
            updateEntityInfo = new CascadeUpdateEntityInfo();
            List<UpdateEntityInfo> massEntityInfos = new ArrayList<>();
            ((CascadeUpdateEntityInfo) updateEntityInfo).setRelatedEntities(massEntityInfos);
            List<Mass> parishMasses = masses.findAllByParishId(id);
            List<String> massIds = new ArrayList<>();
            for (Mass parishMass : parishMasses) {
                massIds.add(parishMass.getId());
                masses.deleteMass(parishMass);
                massEntityInfos.add(new UpdateEntityInfo(parishMass.getId(), UpdateEntityInfo.STATUS.DELETED));
            }
            log.warn(String.format("Cascade remove is executed for mass list: %s", massIds));
        } else {
            updateEntityInfo = new UpdateEntityInfo();
        }

        this.parishService.removeParish(id);

        updateEntityInfo.setId(id);
        updateEntityInfo.setStatus(UpdateEntityInfo.STATUS.DELETED.toString());

        return updateEntityInfo;
    }

    public Parish retrieveParishByUser(String userId) {
        return Optional.ofNullable(this.parishService.getParishByUser(userId))

                .orElseThrow(ResourceNotFoundException::new);
    }

    public List<Parish> filterParishes(String filter, int page, int perPage, String sorting) {
        return parishService.search(filter, page, perPage, sorting);
    }
}
