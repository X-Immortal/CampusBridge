package com.campusbridge.support;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.campusbridge.config.EntityFieldFillHandler;
import com.campusbridge.config.MybatisPlusConfig;
import com.campusbridge.config.UuidTypeHandler;
import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.support.TransactionTemplate;

import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;

@Requires.ContentMySql
@SpringJUnitConfig(ContentMySqlSupport.Database.class)
@ResourceLock("campusbridge_content_test")
public abstract class ContentMySqlSupport {
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected SqlSessionTemplate session;
    @Autowired protected TransactionTemplate transaction;

    @BeforeEach
    void createUsers() {
        jdbc.update("""
                INSERT INTO users(id,email,password_hash)
                VALUES (?,'a@example.test','unused'),(?,'b@example.test','unused')
                """, uid(1), uid(2));
    }

    protected void insertPost() {
        jdbc.update("INSERT INTO posts(id,author_id,title,content,status) VALUES(?,?,'Original','Body','PUBLISHED')",
                uid(10), uid(1));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Database {
        @Bean
        DataSource dataSource() {
            var database = new DriverManagerDataSource(System.getenv("CAMPUSBRIDGE_MYSQL_TEST_URL"),
                    System.getenv().getOrDefault("CAMPUSBRIDGE_MYSQL_TEST_USER", "root"),
                    System.getenv().getOrDefault("CAMPUSBRIDGE_MYSQL_TEST_PASSWORD", ""));
            String name = new JdbcTemplate(database).queryForObject("SELECT DATABASE()", String.class);
            assertThat(name).isEqualTo("campusbridge_content_test");
            var flyway = Flyway.configure().dataSource(database).createSchemas(false).cleanDisabled(false).load();
            flyway.clean();
            flyway.migrate();
            return database;
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new UuidJdbcTemplate(dataSource);
        }

        @Bean
        DataSourceTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        TransactionTemplate transactionTemplate(DataSourceTransactionManager manager) {
            return new TransactionTemplate(manager);
        }

        @Bean
        SqlSessionTemplate session(DataSource dataSource) throws Exception {
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(dataSource);
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.getTypeHandlerRegistry().register(UuidTypeHandler.class);
            configuration.setMapUnderscoreToCamelCase(true);
            factory.setConfiguration(configuration);
            factory.setGlobalConfig(new GlobalConfig()
                    .setMetaObjectHandler(new EntityFieldFillHandler())
                    .setDbConfig(new GlobalConfig.DbConfig()
                            .setInsertStrategy(FieldStrategy.ALWAYS)
                            .setUpdateStrategy(FieldStrategy.ALWAYS)));
            factory.setPlugins(new MybatisPlusConfig().mybatisPlusInterceptor());
            var sessions = factory.getObject();
            for (String module : List.of("account", "chat", "community", "dashboard", "discovery",
                    "file", "governance", "notification", "review", "task")) {
                sessions.getConfiguration().addMappers("com.campusbridge." + module + ".mapper");
            }
            return new SqlSessionTemplate(sessions);
        }
    }
}
