package by.imsha.testing.mongo;

import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.junit.jupiter.api.extension.BeforeTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.regex.Pattern;

public final class MongoDataLoader implements BeforeTestExecutionCallback {
    private static final String INVOCATION_TOKEN = "{invocation}";
    private static final Pattern INVOCATION_ID = Pattern.compile("/\\[test-template-invocation:#(\\d+)]$");

    @Override
    public void beforeTestExecution(ExtensionContext context) {
        var annotation = context.getRequiredTestMethod().getAnnotation(MongoData.class);
        var mongo = SpringExtension.getApplicationContext(context).getBean(MongoTemplate.class);
        var factory = mongo.getMongoDatabaseFactory();
        load(context, factory.getMongoDatabase(), annotation.value());
        for (var database : annotation.databases()) {
            load(context, factory.getMongoDatabase(database.name()), database.fixtures());
        }
    }

    private void load(ExtensionContext context, MongoDatabase database, String[] paths) {
        var loadedFiles = new HashSet<String>();
        for (String path : paths) {
            String file = path;
            try {
                file = resolvePath(path, context);
                if (!loadedFiles.add(file)) {
                    throw new IllegalArgumentException("Repeated Mongo fixture");
                }
                var resource = new ClassPathResource(file, context.getRequiredTestClass().getClassLoader());
                var fixture = Document.parse(resource.getContentAsString(StandardCharsets.UTF_8));
                if (fixture.isEmpty()) {
                    throw new IllegalArgumentException("Expected at least one collection");
                }
                for (String collection : fixture.keySet()) {
                    var documents = fixture.getList(collection, Document.class);
                    if (documents == null || documents.isEmpty()
                            || documents.stream().anyMatch(doc -> doc == null || doc.get("_id") == null)) {
                        throw new IllegalArgumentException("Expected a non-empty array with explicit _id values for " + collection);
                    }
                    database.getCollection(collection).insertMany(documents);
                }
            } catch (Exception exception) {
                throw new IllegalStateException("Mongo fixture for " + context.getUniqueId() + ": " + file, exception);
            }
        }
    }

    private static String resolvePath(String path, ExtensionContext context) {
        if (!path.contains(INVOCATION_TOKEN)) {
            return path;
        }
        var invocation = INVOCATION_ID.matcher(context.getUniqueId());
        if (!invocation.find()) {
            throw new IllegalArgumentException(INVOCATION_TOKEN + " requires a parameterized test invocation");
        }
        return path.replace(INVOCATION_TOKEN, invocation.group(1));
    }
}
