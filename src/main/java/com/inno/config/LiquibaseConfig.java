package com.inno.config;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.liquibase.enabled", havingValue = "true", matchIfMissing = true)
public class LiquibaseConfig {

    @Bean
    public ApplicationRunner liquibaseRunner(@Value("${spring.data.mongodb.uri}") String mongoUri) {
        return args -> {

            try (Database database = DatabaseFactory.getInstance()
                    .openDatabase(
                            mongoUri,
                            null,
                            null,
                            null,
                            null
                    )) {
                Liquibase liquibase = new Liquibase(
                        "db/changelog/db.changelog-master.yaml",
                        new ClassLoaderResourceAccessor(),
                        database
                );

                liquibase.update(
                        new Contexts(),
                        new LabelExpression()
                );

            }
        };
    }
}