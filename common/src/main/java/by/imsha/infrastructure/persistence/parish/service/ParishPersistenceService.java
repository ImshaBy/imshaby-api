package by.imsha.infrastructure.persistence.parish.service;

import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.exception.InvalidFilterException;
import by.imsha.infrastructure.persistence.parish.repository.ParishRepository;
import by.imsha.infrastructure.persistence.parish.projection.ParishExpirationInfo;
import by.imsha.utils.ServiceUtils;
import com.github.rutledgepaulv.qbuilders.builders.GeneralQueryBuilder;
import com.github.rutledgepaulv.qbuilders.conditions.Condition;
import com.github.rutledgepaulv.qbuilders.visitors.MongoVisitor;
import com.github.rutledgepaulv.rqe.pipes.QueryConversionPipeline;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;

@Service
@RequiredArgsConstructor
public class ParishPersistenceService {
    private final ParishRepository parishRepository;

    private final QueryConversionPipeline pipeline = QueryConversionPipeline.defaultPipeline();
    private final MongoVisitor mongoVisitor = new MongoVisitor();

    public Parish save(Parish parish) {
        return parishRepository.save(parish);
    }

    public Parish findByUserId(String userId) {
        return parishRepository.findByUserId(userId);
    }

    public Optional<Parish> findByIdForUpdate(String id) {
        return parishRepository.findOneById(id);
    }

    public Optional<Parish> findById(String id) {
        return parishRepository.findById(id);
    }

    public void deleteParishById(String id) {
        parishRepository.deleteParishById(id);
    }

    public List<Parish> search(String filter, int offset, int limit, String sort) {
        int[] bounds = ServiceUtils.calculateOffsetAndLimit(offset, limit);
        Query query;
        try {
            Condition<GeneralQueryBuilder> condition = pipeline.apply(filter, Parish.class);
            query = ServiceUtils.buildMongoQuery(sort, bounds[0], bounds[1], condition, mongoVisitor);
        } catch (RuntimeException exception) {
            throw new InvalidFilterException(filter, exception);
        }
        return parishRepository.search(query, Parish.class);
    }

    public Set<String> findIdsByCityAndStateNot(String cityId, Parish.State state) {
        Query query = Query.query(where("state").ne(state).and("cityId").is(cityId));
        query.fields().include("id");
        return parishRepository.search(query, Parish.class).stream().map(Parish::getId).collect(Collectors.toSet());
    }

    public List<Parish> findByCityIdAndState(String cityId, Parish.State state) {
        return parishRepository.findByCityIdAndState(cityId, state);
    }

    public List<Parish> findAllNotApprovedAndNotDisabled() {
        return parishRepository.findAllNotApprovedAndNotDisabled();
    }

    public List<Parish> findAllExceptApproved() {
        return parishRepository.findAllExceptApproved();
    }

    public Optional<Parish> findParishByKey(String key) {
        return parishRepository.findParishByKey(key);
    }

    public ParishExpirationInfo getParishExpirationData(LocalDateTime at) {
        return parishRepository.getParishExpirationData(at);
    }

    public Set<String> findCityIdsByParishState(Parish.State state) {
        return parishRepository.findByState(state).stream()
                .map(Parish::getCityId)
                .collect(Collectors.toSet());
    }
}
