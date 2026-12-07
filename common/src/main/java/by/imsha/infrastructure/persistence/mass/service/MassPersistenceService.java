package by.imsha.infrastructure.persistence.mass.service;

import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.exception.InvalidFilterException;
import by.imsha.infrastructure.persistence.mass.repository.MassRepository;
import by.imsha.utils.ServiceUtils;
import com.github.rutledgepaulv.qbuilders.builders.GeneralQueryBuilder;
import com.github.rutledgepaulv.qbuilders.conditions.Condition;
import com.github.rutledgepaulv.qbuilders.visitors.MongoVisitor;
import com.github.rutledgepaulv.rqe.pipes.QueryConversionPipeline;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MassPersistenceService {
    private final MassRepository massRepository;
    private final MongoTemplate mongoTemplate;
    private final QueryConversionPipeline pipeline = QueryConversionPipeline.defaultPipeline();
    private final MongoVisitor mongoVisitor = new MongoVisitor();

    public Mass insert(Mass mass) {
        return massRepository.insert(mass);
    }

    public boolean existsById(String id) {
        return massRepository.existsById(id);
    }

    public Mass save(Mass mass) {
        return massRepository.save(mass);
    }

    public void delete(Mass mass) {
        massRepository.delete(mass);
    }

    public List<Mass> deleteByParishId(String parishId) {
        return massRepository.deleteByParishId(parishId);
    }

    public Optional<Mass> findById(String id) {
        return massRepository.findById(id);
    }

    public boolean addExdate(String id, Mass.CalendarDescription calendar, Instant start) {
        var query = activeMass(id).addCriteria(Criteria.where("calendar.dtstart").is(calendar.dtstart())
                .and("calendar.rrule").is(calendar.rrule())
                .and("calendar.timezone").is(calendar.timezone()));
        var update = new Update().addToSet("calendar.exdates", start).set("lastModifiedDate", LocalDateTime.now());
        return mongoTemplate.updateFirst(query, update, Mass.class).getMatchedCount() > 0;
    }

    public boolean markDeletedIfActive(String id) {
        var update = new Update().set("deleted", true).set("lastModifiedDate", LocalDateTime.now());
        return mongoTemplate.updateFirst(activeMass(id), update, Mass.class).getMatchedCount() > 0;
    }

    private static Query activeMass(String id) {
        return Query.query(Criteria.where("_id").is(id).and("deleted").ne(true));
    }

    public List<Mass> search(String filter, int offset, int limit, String sort) {
        int[] offsetAndLimit = ServiceUtils.calculateOffsetAndLimit(offset, limit);
        Query query;
        try {
            Condition<GeneralQueryBuilder> condition = pipeline.apply(filter, Mass.class);
            query = ServiceUtils.buildMongoQuery(sort, offsetAndLimit[0], offsetAndLimit[1], condition, mongoVisitor);
        } catch (RuntimeException exception) {
            throw new InvalidFilterException(filter, exception);
        }
        return mongoTemplate.find(query, Mass.class);
    }

    public List<Mass> findAllByParishId(String parishId) {
        return massRepository.findByParishId(parishId);
    }

    public List<Mass> findActiveByCityId(String cityId) {
        return massRepository.findByCityIdAndDeleted(cityId, false);
    }

    public List<Mass> findActiveByParishId(String parishId) {
        return massRepository.findByParishIdAndDeletedNot(parishId, true);
    }
}
