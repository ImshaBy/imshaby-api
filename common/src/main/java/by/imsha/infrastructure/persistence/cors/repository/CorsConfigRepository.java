package by.imsha.infrastructure.persistence.cors.repository;

import by.imsha.infrastructure.persistence.mongo.repository.QuerableMongoRepository;

import by.imsha.infrastructure.persistence.cors.entity.Cors;

public interface CorsConfigRepository extends QuerableMongoRepository<Cors, String> {
}