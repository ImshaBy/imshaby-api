package by.imsha.infrastructure.persistence.mass.repository;

import by.imsha.infrastructure.persistence.mongo.repository.QuerableMongoRepository;

import by.imsha.infrastructure.persistence.mass.entity.Mass;

import java.util.List;

/**
 * @author Alena Misan
 */
public interface MassRepository extends QuerableMongoRepository<Mass, String> {
    List<Mass> findByParishId(String parishId);
    List<Mass> findByParishIdAndDeletedNot(String parishId, boolean deleted);
    List<Mass> deleteByParishId(String parishId);
    List<Mass> findByCityIdAndDeleted(String cityId, boolean deleted);
}
