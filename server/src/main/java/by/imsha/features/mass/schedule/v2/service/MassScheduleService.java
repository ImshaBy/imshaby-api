package by.imsha.features.mass.schedule.v2.service;

import api_specification.by.imsha.server.mass_schedule.v2.server.model.MassScheduleDetails;
import api_specification.by.imsha.server.mass_schedule.v2.server.model.MassScheduleInput;
import by.imsha.features.mass.schedule.v2.mapper.MassScheduleMapper;
import by.imsha.domain.mass.service.MassDomainService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;

import static by.imsha.features.mass.schedule.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("massScheduleService" + COMPONENT_VERSION)
@RequiredArgsConstructor
public class MassScheduleService {

    private final MassDomainService massDomainService;
    private final MassScheduleMapper mapper;

    public MassScheduleDetails create(MassScheduleInput input) {
        var mass = mapper.toMass(input);
        return mapper.toDetails(massDomainService.create(mass));
    }

    public MassScheduleDetails get(String id) {
        return mapper.toDetails(massDomainService.getRequiredActive(id));
    }

    public void cancelOccurrence(String id, OffsetDateTime start) {
        massDomainService.cancelOccurrence(id, start.toInstant());
    }

    public void cancelSeries(String id) {
        massDomainService.cancelSeries(id);
    }
}
