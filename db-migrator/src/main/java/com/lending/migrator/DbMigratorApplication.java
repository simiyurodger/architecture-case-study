package com.lending.migrator;

import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.context.annotation.Bean;

@Slf4j
@SpringBootApplication(
        exclude = {HibernateJpaAutoConfiguration.class},
        excludeName = {"org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration"}
)
public class DbMigratorApplication {

    public static void main(String[] args) {
        System.exit(SpringApplication.exit(SpringApplication.run(DbMigratorApplication.class, args)));
    }

    @Bean
    CommandLineRunner runMigrations(Flyway flyway) {
        return args -> {
            log.info("Starting on-demand Flyway database migration...");
            var result = flyway.migrate();
            log.info("Migrations completed successfully. Applied {} migrations. Target schema version: {}",
                    result.migrationsExecuted, result.targetSchemaVersion);
        };
    }
}
