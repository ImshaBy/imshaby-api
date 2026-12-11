package by.imsha.testing.mongo;

import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(MongoDataLoader.class)
public @interface MongoData {
    String[] value() default {};

    Database[] databases() default {};

    @interface Database {
        String name();

        String[] fixtures();
    }
}
