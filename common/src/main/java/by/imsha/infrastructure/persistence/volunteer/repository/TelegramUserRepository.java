package by.imsha.infrastructure.persistence.volunteer.repository;

import by.imsha.infrastructure.persistence.volunteer.entity.TelegramUser;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface TelegramUserRepository extends Repository<TelegramUser, String> {
    @Aggregation(pipeline = {
            """
            { $match: { $expr: { $and: [
                { $eq: ["$emailVerified", true] },
                { $eq: [{ $type: "$email" }, "string"] }
            ] } } }
            """,
            "{ $project: { email: { $toLower: { $trim: { input: '$email' } } } } }",
            "{ $match: { email: { $ne: '' } } }",
            "{ $group: { _id: '$email' } }",
            "{ $sort: { _id: 1 } }"
    })
    List<String> findConnectedEmails();
}
