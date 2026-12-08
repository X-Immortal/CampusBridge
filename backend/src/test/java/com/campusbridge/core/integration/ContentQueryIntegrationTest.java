package com.campusbridge.core.integration;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.ContentItemView;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.discovery.enums.ContentSort;
import com.campusbridge.core.discovery.dto.query.ContentQuery;
import java.util.Set;
import com.campusbridge.core.discovery.mapper.ContentMapper;
import com.campusbridge.core.discovery.service.impl.ContentServiceImpl;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises the real UNION queries using session-local tables.
 * Uses H2 by default or an explicitly supplied MySQL database ending in _test.
 */
class ContentQueryIntegrationTest {
    private LocalDateTime baseTime;

    private Connection connection;
    private SqlSession session;
    private JdbcTemplate jdbc;
    private ContentServiceImpl content;

    @BeforeEach
    void initializeSessionTables() throws Exception {
        String mysqlUrl = System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL");
        if (mysqlUrl == null || mysqlUrl.isBlank()) {
            connection = DriverManager.getConnection(
                    "jdbc:h2:mem:content_" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
        } else {
            connection = DriverManager.getConnection(mysqlUrl,
                    System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_USER", "root"),
                    System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD", ""));
            assertThat(connection.getCatalog()).endsWith("_test");
        }
        SingleConnectionDataSource dataSource = new SingleConnectionDataSource(connection, true);
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TEMPORARY TABLE user_profiles(user_id BIGINT PRIMARY KEY,nickname VARCHAR(50))");
        jdbc.update("INSERT INTO user_profiles VALUES(1,'同学一')");
        baseTime = jdbc.queryForObject("SELECT CURRENT_TIMESTAMP", LocalDateTime.class).withNano(0);
        jdbc.execute("""
                CREATE TEMPORARY TABLE posts (
                    id BIGINT PRIMARY KEY, author_id BIGINT,
                    title VARCHAR(100), content TEXT, status VARCHAR(30),
                    created_at TIMESTAMP, updated_at TIMESTAMP)
                """);
        jdbc.execute("CREATE TEMPORARY TABLE post_tags(post_id BIGINT, tag VARCHAR(20))");
        jdbc.execute("""
                CREATE TEMPORARY TABLE tasks (
                    id BIGINT PRIMARY KEY, requester_id BIGINT, category VARCHAR(30),
                    title VARCHAR(100), description TEXT, status VARCHAR(30),
                    campus VARCHAR(50), location VARCHAR(120), delivery_location VARCHAR(120),
                    reward_type VARCHAR(30), reward_description VARCHAR(200), reward_amount INT,
                    deadline TIMESTAMP NULL, created_at TIMESTAMP, updated_at TIMESTAMP)
                """);
        Configuration configuration = new Configuration(
                new Environment("test", new JdbcTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(ContentMapper.class);
        session = new SqlSessionFactoryBuilder().build(configuration).openSession(true);
        content = new ContentServiceImpl(session.getMapper(ContentMapper.class));
    }

    @AfterEach
    void closeSessionTables() throws Exception {
        if (session != null) {
            session.close();
        }
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    void totalAndDeepPagesIncludeMoreThanFiveHundredItemsPerType() throws Exception {
        try (PreparedStatement posts = connection.prepareStatement(
                "INSERT INTO posts VALUES (?,1,'Post','Body','PUBLISHED',?,?)");
             PreparedStatement tasks = connection.prepareStatement(
                     "INSERT INTO tasks VALUES (?,1,'ERRAND','Task','Body','OPEN',"
                             + "'North','Gate',NULL,'FREE',NULL,NULL,?,?,?)")) {
            for (int i = 1; i <= 620; i++) {
                posts.setLong(1, i);
                posts.setObject(2, baseTime.plusSeconds(i));
                posts.setObject(3, baseTime.plusSeconds(i));
                posts.addBatch();
            }
            for (int i = 1; i <= 630; i++) {
                tasks.setLong(1, i);
                tasks.setObject(2, baseTime.plusDays(1));
                tasks.setObject(3, baseTime.plusSeconds(i));
                tasks.setObject(4, baseTime.plusSeconds(i));
                tasks.addBatch();
            }
            posts.executeBatch();
            tasks.executeBatch();
        }
        PagedResult<ContentItemView> page = query(null, ContentSort.CREATED_AT, 13, 100);
        assertThat(page.total()).isEqualTo(1250);
        assertThat(page.items()).hasSize(50);
        assertThat(query(Set.of(ContentItemType.POST), ContentSort.CREATED_AT, 7, 100).items()).hasSize(20);
        assertThat(query(Set.of(ContentItemType.POST), ContentSort.CREATED_AT, 7, 100).total()).isEqualTo(620);
        PagedResult<ContentItemView> hugePage =
                query(null, ContentSort.CREATED_AT, Integer.MAX_VALUE, 100);
        assertThat(hugePage.total()).isEqualTo(1250);
        assertThat(hugePage.items()).isEmpty();
    }

    @Test
    void contentReturnsCategoryStatusAndRewardDataWithoutDisplayFormatting() {
        post(1, "PUBLISHED", baseTime);
        task(1, "OPEN", baseTime.plusSeconds(1), baseTime.plusDays(1));
        jdbc.update("UPDATE tasks SET reward_type='ONLINE', reward_amount=5, reward_description='Thank you'"
                + " WHERE id=1");
        var task = query(Set.of(ContentItemType.TASK), null, 1, 20).items().get(0);
        assertThat(task.authorName()).isEqualTo("同学一");
        assertThat(task.category()).isEqualTo("ERRAND");
        assertThat(task.status()).isEqualTo("OPEN");
        assertThat(task.rewardType()).isEqualTo(com.campusbridge.core.task.enums.RewardType.ONLINE);
        assertThat(task.rewardAmount()).isEqualTo(5);
        assertThat(task.rewardDescription()).isEqualTo("Thank you");
        jdbc.update("INSERT INTO post_tags VALUES (1,'校园互助')");
        var post = query(Set.of(ContentItemType.POST), null, 1, 20).items().get(0);
        assertThat(post.category()).isNull();
        assertThat(post.tags()).containsExactly("校园互助");
        assertThat(post.rewardType()).isNull();
        assertThat(post.rewardAmount()).isNull();
        assertThat(post.rewardDescription()).isNull();
    }

    @Test
    void feedOnlyListsPublishedPostsAndRecruitingTasks() {
        post(1, "PUBLISHED", baseTime);
        post(2, "CLOSED", baseTime);
        post(3, "DRAFT", baseTime);
        post(4, "HIDDEN", baseTime);
        post(5, "DELETED", baseTime);
        post(6, "PENDING_REVIEW", baseTime);
        post(7, "REJECTED", baseTime);
        task(1, "OPEN", baseTime, baseTime.plusDays(1));

        task(3, "PENDING_REVIEW", baseTime, null);
        task(4, "REJECTED", baseTime, null);
        task(5, "CANCELLED", baseTime, baseTime.plusDays(1));
        task(6, "IN_PROGRESS", baseTime, baseTime.plusDays(1));
        task(7, "COMPLETED", baseTime, baseTime.plusDays(1));
        task(8, "TERMINATED", baseTime, baseTime.plusDays(1));
        task(9, "OPEN", baseTime, baseTime);
        task(10, "OPEN", baseTime, baseTime.minusDays(1));
        assertThat(query(null, ContentSort.CREATED_AT, 1, 20).total()).isEqualTo(2);
        assertThat(query(Set.of(ContentItemType.POST), null, 1, 20).items())
                .extracting(ContentItemView::sourceId).containsExactly(1L);
        assertThat(query(Set.of(ContentItemType.TASK), null, 1, 20).items())
                .extracting(ContentItemView::sourceId).containsExactly(1L);
    }

    @Test
    void createdSortIgnoresLastEditAndDeadlineSortUsesEarliestDeadlineBeforePosts() {
        post(1, "PUBLISHED", baseTime.plusDays(3));
        task(1, "OPEN", baseTime.plusDays(2), baseTime.plusDays(5));
        task(2, "OPEN", baseTime.plusDays(1), baseTime.plusDays(4));
        jdbc.update("UPDATE tasks SET updated_at=? WHERE id=2", baseTime.plusDays(20));
        assertThat(query(null, ContentSort.CREATED_AT, 1, 20).items())
                .extracting(ContentItemView::itemType)
                .containsExactly(ContentItemType.POST,
                        ContentItemType.TASK, ContentItemType.TASK);
        PagedResult<ContentItemView> deadlines = query(null, ContentSort.DEADLINE, 1, 20);
        assertThat(deadlines.items()).extracting(ContentItemView::sourceId)
                .containsExactly(2L, 1L, 1L);
        assertThat(deadlines.items().get(0).sortTime()).isEqualTo(baseTime.plusDays(4));
        assertThat(deadlines.items().get(2).itemType()).isEqualTo(ContentItemType.POST);
        assertThat(deadlines.items().get(2).sortTime()).isNull();
        assertThat(query(null, null, 1, 20).items())
                .extracting(ContentItemView::createdAt)
                .containsExactly(baseTime.plusDays(3), baseTime.plusDays(2), baseTime.plusDays(1));
    }

    @Test
    void keywordIsBoundAsDataAndEqualDatesHaveStableOrdering() {
        post(1, "PUBLISHED", baseTime);
        post(2, "PUBLISHED", baseTime);
        task(1, "OPEN", baseTime, baseTime.plusDays(1));
        var filter = new ContentQuery();
        filter.setKeyword("' OR 1=1 --");
        assertThat(content.listContent(filter).total()).isZero();
        assertThat(query(Set.of(ContentItemType.POST), ContentSort.CREATED_AT, 1, 20).items())
                .extracting(ContentItemView::sourceId).containsExactly(2L, 1L);
    }

    private PagedResult<ContentItemView> query(
            Set<ContentItemType> types, ContentSort sort, Integer page, Integer size) {
        var query = new ContentQuery();
        query.setItemTypes(types);
        query.setSortBy(sort);
        query.setPage(page);
        query.setSize(size);
        return content.listContent(query);
    }

    private void post(long id, String status, LocalDateTime createdAt) {
        jdbc.update("INSERT INTO posts VALUES (?,1,'Post','Body',?,?,?)",
                id, status, createdAt, createdAt);
    }

    private void task(long id, String status, LocalDateTime createdAt, LocalDateTime deadline) {
        jdbc.update("INSERT INTO tasks VALUES (?,1,'ERRAND','Task','Body',?,'North',"
                        + "'Gate',NULL,'FREE',NULL,NULL,?,?,?)",
                id, status, deadline, createdAt, createdAt);
    }
}
