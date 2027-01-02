package com.campusbridge.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_DEMO_TEST_MYSQL_URL", matches = ".+")
class DemoSeedMySqlTest {
    private static final String SEED_PROPERTY = "campusbridge.demo-seed.script=";
    private static final String SEED_SCRIPT = "../deploy/mysql/reseed_demo_data.sql";
    private final DataSource dataSource = new DriverManagerDataSource(
            System.getenv("CAMPUSBRIDGE_DEMO_TEST_MYSQL_URL"),
            System.getenv("CAMPUSBRIDGE_DEMO_TEST_MYSQL_USER"),
            System.getenv("CAMPUSBRIDGE_DEMO_TEST_MYSQL_PASSWORD"));
    private final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class, FlywayAutoConfiguration.class))
            .withBean(DataSource.class, () -> dataSource)
            .withUserConfiguration(DemoSeedInitializer.class)
            .withPropertyValues("spring.flyway.create-schemas=false");

    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void cleanDedicatedDatabase() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("campusbridge_demo_test");
        Flyway.configure().dataSource(dataSource).createSchemas(false).cleanDisabled(false).load().clean();
    }

    @Test
    void importsDemoDataAfterFlywayMigratesTheEmptyDatabase() {
        contextRunner.withPropertyValues(SEED_PROPERTY + SEED_SCRIPT).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = 'chenyue@campusbridge.test'",
                    Integer.class)).isEqualTo(1);
            try (var files = jdbc.queryForStream("SELECT relative_path, size FROM files",
                    (row, index) -> Map.entry(row.getString(1), row.getLong(2)))) {
                assertThat(files.toList()).isNotEmpty().allSatisfy(file -> {
                    var name = Path.of(file.getKey());
                    assertThat(name.getParent()).isEqualTo(Path.of("demo"));
                    var path = Path.of("../deploy/demo-files").resolve(name.getFileName());
                    assertThat(path).isRegularFile().hasSize(file.getValue());
                });
            }
        });
    }

    @Test
    void skipsImportOnRestartWhenUsersExist() {
        contextRunner.withPropertyValues(SEED_PROPERTY + SEED_SCRIPT).run(context -> {
            assertThat(context).hasNotFailed();
            jdbc.update("UPDATE users SET email = 'local-edit@example.test' WHERE email = 'chenyue@campusbridge.test'");
        });

        contextRunner.withPropertyValues(SEED_PROPERTY + SEED_SCRIPT).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = 'local-edit@example.test'",
                    Integer.class)).isEqualTo(1);
        });
    }

    @Test
    void skipsImportWhenScriptIsNotConfigured() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isZero();
        });
    }

    @Test
    void failsStartupWhenConfiguredScriptIsMissing() {
        contextRunner.withPropertyValues(SEED_PROPERTY + temporaryDirectory.resolve("missing.sql")).run(context ->
                assertThat(context).hasFailed());
    }

    @Test
    void rollsBackWhenSeedScriptFailsPartway() throws Exception {
        Path invalidScript = temporaryDirectory.resolve("invalid.sql");
        Files.writeString(invalidScript, """
                START TRANSACTION;
                INSERT INTO users(id,email,password_hash)
                VALUES (X'01950000000070008000000000000001','incomplete@example.test', 'unused');
                INSERT INTO nonexistent_table VALUES (1);
                COMMIT;
                """);

        contextRunner.withPropertyValues(SEED_PROPERTY + invalidScript).run(context ->
                assertThat(context).hasFailed());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isZero();
    }
}
