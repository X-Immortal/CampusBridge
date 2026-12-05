package com.campusbridge.core.file.service;

import com.campusbridge.core.file.mapper.FileMapper;


import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.campusbridge.config.TimeFieldFillHandler;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.account.dto.request.CreateVerificationRequest;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.IdentityCipher;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.mapper.UserProfileMapper;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.account.service.impl.UserProfileServiceImpl;
import com.campusbridge.core.account.service.impl.VerificationServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_MYSQL_TEST_URL", matches = ".+")
class AccountFilePersistenceIntegrationTest {
    private static DriverManagerDataSource dataSource;
    private static JdbcTemplate jdbc;
    private static SqlSessionFactory sessions;
    @TempDir
    Path root;
    private TransactionTemplate transaction;
    private UserProfileServiceImpl profiles;
    private VerificationServiceImpl verification;
    private FileService files;

    @BeforeAll
    static void initializeDatabase() throws Exception {
        dataSource = new DriverManagerDataSource(System.getenv("CAMPUSBRIDGE_MYSQL_TEST_URL"),
                System.getenv().getOrDefault("CAMPUSBRIDGE_MYSQL_TEST_USER", "root"),
                System.getenv().getOrDefault("CAMPUSBRIDGE_MYSQL_TEST_PASSWORD", ""));
        jdbc = new JdbcTemplate(dataSource);
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("campusbridge_content_test");
        String schema = Files.readString(Path.of("../deploy/mysql/schema.sql"))
                .replace("CREATE SCHEMA IF NOT EXISTS campusbridge;", "").replace("USE campusbridge;", "");
        try (Connection connection = dataSource.getConnection()) {
            connection.createStatement().execute("SET FOREIGN_KEY_CHECKS=0");
            Matcher tables = Pattern.compile("CREATE TABLE `([^`]+)`").matcher(schema);
            while (tables.find()) {
                connection.createStatement().execute("DROP TABLE IF EXISTS " + tables.group(1));
            }
            ScriptUtils.executeSqlScript(connection, new ByteArrayResource(schema.getBytes(StandardCharsets.UTF_8)));
            connection.createStatement().execute("SET FOREIGN_KEY_CHECKS=1");
        }
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        factory.setConfiguration(configuration);
        factory.setGlobalConfig(new GlobalConfig()
                .setMetaObjectHandler(new TimeFieldFillHandler())
                .setDbConfig(new GlobalConfig.DbConfig()
                        .setInsertStrategy(FieldStrategy.ALWAYS)
                        .setUpdateStrategy(FieldStrategy.ALWAYS)));
        sessions = factory.getObject();
        configuration.addMapper(FileMapper.class);
        configuration.addMapper(UserMapper.class);
        configuration.addMapper(UserProfileMapper.class);
        configuration.addMapper(CampusVerificationMapper.class);
    }

    @BeforeEach
    void setUp() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            connection.createStatement().execute("SET FOREIGN_KEY_CHECKS=0");
            for (String table : List.of("campus_verifications", "user_profiles", "files", "users")) {
                connection.createStatement().execute("TRUNCATE TABLE " + table);
            }
            connection.createStatement().execute("SET FOREIGN_KEY_CHECKS=1");
        }
        jdbc.update("INSERT INTO users(id,email,password_hash) VALUES(1,'file-owner@example.test','unused'),"
                + "(2,'file-other@example.test','unused')");
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(1,'Owner'),(2,'Reader')");
        SqlSessionTemplate session = new SqlSessionTemplate(sessions);
        files = new FileService(session.getMapper(FileMapper.class), root.toString());
        files.initialize();
        profiles = new UserProfileServiceImpl(session.getMapper(UserMapper.class),
                null, session.getMapper(UserProfileMapper.class), new ObjectMapper(),
                mock(CreditLedger.class), new ContentChecker(), new IdentityCipher("test-only"),
                mock(ApplicationEventPublisher.class), session.getMapper(CampusVerificationMapper.class), files, null);
        verification = new VerificationServiceImpl(session.getMapper(CampusVerificationMapper.class),
                session.getMapper(UserMapper.class), files, new IdentityCipher("test-only"),
                mock(ApplicationEventPublisher.class));
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    @Test
    void avatarDatabaseFailureKeepsPreviousReferenceAndRemovesNewFile() throws Exception {
        transaction.executeWithoutResult(status -> profiles.updateAvatar(1L, image()));
        Long original = jdbc.queryForObject("SELECT avatar_file_id FROM user_profiles WHERE user_id=1", Long.class);
        jdbc.execute("CREATE TRIGGER reject_avatar BEFORE UPDATE ON user_profiles FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test profile write failure'");
        try {
            assertThatThrownBy(() -> transaction.executeWithoutResult(status -> profiles.updateAvatar(1L, image())))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("DROP TRIGGER reject_avatar");
        }
        assertThat(jdbc.queryForObject("SELECT avatar_file_id FROM user_profiles WHERE user_id=1", Long.class))
                .isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files", Integer.class)).isEqualTo(1);
        assertThat(fileCount()).isEqualTo(1);
        assertThat(profiles.readAvatar(1L).resource().contentLength()).isPositive();
    }

    @Test
    void verificationDatabaseFailureRollsBackMetadataAndActualImage() {
        jdbc.execute("CREATE TRIGGER reject_verification BEFORE INSERT ON campus_verifications FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test verification write failure'");
        try {
            assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                    verification.submitImage(1L, request(), List.of(image()))))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("DROP TRIGGER reject_verification");
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM campus_verifications", Integer.class)).isZero();
        assertThat(fileCount()).isZero();
    }

    @Test
    void committedVerificationIsPrivateAndDuplicateSubmissionDoesNotCreateFiles() throws Exception {
        var submitted = transaction.execute(status -> verification.submitImage(1L, request(), List.of(image())));
        assertThat(verification.readImage(1L, UserRole.USER, submitted.id()).resource().contentLength()).isPositive();
        assertThat(verification.readImage(2L, UserRole.ADMIN, submitted.id()).resource().contentLength()).isPositive();
        assertThatThrownBy(() -> verification.readImage(2L, UserRole.USER, submitted.id()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                verification.submitImage(1L, request(), List.of(image())))).isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM files", Integer.class)).isEqualTo(1);
        assertThat(fileCount()).isEqualTo(1);
    }

    private CreateVerificationRequest request() {
        CreateVerificationRequest request = new CreateVerificationRequest();
        request.setRealName("Test Student");
        request.setStudentNumber("test-123");
        request.setSchool("Test Campus");
        return request;
    }

    private MockMultipartFile image() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
            return new MockMultipartFile("files", "test.png", "image/png", bytes.toByteArray());
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private long fileCount() {
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).count();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
