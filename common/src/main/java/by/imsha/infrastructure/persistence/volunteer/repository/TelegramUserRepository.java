package by.imsha.infrastructure.persistence.volunteer.repository;

import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class TelegramUserRepository {
    private static final String DATABASE = "imshaby-bot";
    private static final String COLLECTION = "users";
    private static final List<Document> CONNECTED_EMAILS_PIPELINE = List.of(
            Document.parse("""
            { $match: { $expr: { $and: [
                { $eq: ["$emailVerified", true] },
                { $eq: [{ $type: "$email" }, "string"] }
            ] } } }
            """),
            Document.parse("{ $project: { email: { $toLower: { $trim: { input: '$email' } } } } }"),
            Document.parse("{ $match: { email: { $ne: '' } } }"),
            Document.parse("{ $group: { _id: '$email' } }"),
            Document.parse("{ $sort: { _id: 1 } }")
    );

    private final MongoDatabaseFactory mongo;

    public List<String> findConnectedEmails() {
        return mongo.getMongoDatabase(DATABASE).getCollection(COLLECTION)
                .aggregate(CONNECTED_EMAILS_PIPELINE)
                .map(document -> document.getString("_id"))
                .into(new ArrayList<>());
    }
}
