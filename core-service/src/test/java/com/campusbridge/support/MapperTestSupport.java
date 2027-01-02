package com.campusbridge.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.campusbridge.config.UuidTypeHandler;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs mapper queries on one rollback-only connection, using H2 when MySQL is absent. */
public abstract class MapperTestSupport {
    protected JdbcTemplate jdbc;
    private Connection connection;
    private SqlSession session;

    protected <T> T openMapper(Class<T> type) throws SQLException {
        String url = System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL");
        if (url == null || url.isBlank()) {
            connection = DriverManager.getConnection(
                    "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE", "sa", "");
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/h2/mapper-schema.sql"));
        } else {
            connection = DriverManager.getConnection(url,
                    System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_USER", "root"),
                    System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD", ""));
            assertThat(connection.getCatalog()).endsWith("_test");
        }
        connection.setAutoCommit(false);
        var source = new SingleConnectionDataSource(connection, true);
        jdbc = new UuidJdbcTemplate(source);
        var config = new MybatisConfiguration(new Environment("test", new JdbcTransactionFactory(), source));
        config.getTypeHandlerRegistry().register(UuidTypeHandler.class);
        config.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.getGlobalConfig(config)
                .setMetaObjectHandler(new com.campusbridge.config.EntityFieldFillHandler());
        config.addMapper(type);
        session = new MybatisSqlSessionFactoryBuilder().build(config).openSession(false);
        return session.getMapper(type);
    }

    @AfterEach
    void rollbackFixture() throws SQLException {
        try (var openConnection = connection; var openSession = session) {
            if (openConnection != null && !openConnection.getAutoCommit()) {
                openConnection.rollback();
            }
        }
    }
}
