package by.imsha.features.mass.map;

import by.imsha.meilisearch.reader.MassSearchFilter;
import by.imsha.meilisearch.reader.MeilisearchReader;
import by.imsha.rest.dto.MassCoordinatesResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.OffsetDateTime;

import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
public class MassMapService {
    private static final ZoneOffset BEL_ZONE_OFFSET = ZoneOffset.ofHours(3);

    private final MeilisearchReader meilisearchReader;
    private final MassCoordinatesMapper mapper;
    private final UnapprovedParishesService unapprovedParishes;

    public MassCoordinatesResponse search(OffsetDateTime from, OffsetDateTime to, String locale) {
        OffsetDateTime end = to == null
                ? from.withOffsetSameInstant(BEL_ZONE_OFFSET).with(LocalTime.MAX)
                : to;
        var masses = meilisearchReader.searchNearestMasses(MassSearchFilter.builder()
                .dateTimeFrom(from)
                .dateTimeTo(end)
                .build());
        return mapper.map(masses, unapprovedParishes.get(locale));
    }
}
