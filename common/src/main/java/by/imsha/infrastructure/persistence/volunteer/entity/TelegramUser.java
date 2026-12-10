package by.imsha.infrastructure.persistence.volunteer.entity;

import org.springframework.data.mongodb.core.mapping.Document;

@Document("users")
public record TelegramUser(String id) {}
