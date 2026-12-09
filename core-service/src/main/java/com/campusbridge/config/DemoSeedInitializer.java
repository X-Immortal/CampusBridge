package com.campusbridge.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;

@Component
@DependsOnDatabaseInitialization
class DemoSeedInitializer {
    private final DataSource dataSource;
    private final String scriptPath;

    DemoSeedInitializer(DataSource dataSource, @Value("${campusbridge.demo-seed.script:}") String scriptPath) {
        this.dataSource = dataSource;
        this.scriptPath = scriptPath;
    }

    @PostConstruct
    void seedEmptyDatabase() {
        if (scriptPath.isBlank()) {
            return;
        }

        TransactionTemplate transaction = new TransactionTemplate(new JdbcTransactionManager(dataSource));
        transaction.executeWithoutResult(status -> {
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            long users = jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class);
            if (users == 0) {
                ResourceDatabasePopulator populator = new ResourceDatabasePopulator(new FileSystemResource(scriptPath));
                populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
                populator.execute(dataSource);
            }
        });
    }
}
