package com.campusbridge.integration;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.discovery.dto.query.ContentQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;
import com.campusbridge.discovery.enums.ContentItemStatus;
import com.campusbridge.discovery.enums.ContentItemType;
import com.campusbridge.discovery.enums.ContentSort;
import com.campusbridge.discovery.mapper.ContentMapper;
import com.campusbridge.discovery.service.impl.ContentServiceImpl;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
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
import org.springframework.jdbc.support.GeneratedKeyHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContentQueryIntegrationTest {
    private static final String INSERT_POST = """
            INSERT INTO posts(author_id,title,content,status,created_at,updated_at)
            VALUES (?,?,'Body',?,?,?)
            """;
    private static final String INSERT_TASK = """
            INSERT INTO tasks(requester_id,title,category,matching_mode,description,status,campus,location,
                deadline,delivery_deadline,reward_type,completion_standard,created_at,updated_at,
                provider_id,accepted_at,cancelled_at,cancellation_reason)
            VALUES (?,?,'ERRAND','DIRECT_ACCEPT','Body',?,'浦口','Gate',?,?,'FREE','Deliver',?,?,?,?,?,?)
            """;

    private final String keyword = UUID.randomUUID().toString();
    private LocalDateTime baseTime;
    private long author;
    private long follower;
    private long firstFileId;
    private long secondFileId;
    private Connection connection;
    private SqlSession session;
    private JdbcTemplate jdbc;
    private ContentServiceImpl content;

    @BeforeEach
    void initializeFixture() throws Exception {
        String mysqlUrl = System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL");
        boolean mysql = mysqlUrl != null && !mysqlUrl.isBlank();
        connection = mysql
                ? DriverManager.getConnection(mysqlUrl,
                        System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_USER", "root"),
                        System.getenv().getOrDefault("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD", ""))
                : DriverManager.getConnection(
                        "jdbc:h2:mem:content_" + keyword + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE", "sa", "");
        var dataSource = new SingleConnectionDataSource(connection, true);
        jdbc = new JdbcTemplate(dataSource);
        if (mysql) {
            assertThat(connection.getCatalog()).endsWith("_test");
        } else {
            createH2Tables();
        }

        connection.setAutoCommit(false);
        author = insert("INSERT INTO users(email,password_hash) VALUES (?,'unused')", keyword + "@example.test");
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES (?,'同学一')", author);
        follower = insert("INSERT INTO users(email,password_hash) VALUES (?,'unused')", keyword + "+f@example.test");
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES (?,'同学二')", follower);
        firstFileId = insertFile("first.png");
        secondFileId = insertFile("second.png");
        baseTime = jdbc.queryForObject("SELECT CURRENT_TIMESTAMP", LocalDateTime.class).withNano(0);

        var configuration = new Configuration(new Environment("test", new JdbcTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(ContentMapper.class);
        session = new SqlSessionFactoryBuilder().build(configuration).openSession(false);
        content = new ContentServiceImpl(session.getMapper(ContentMapper.class), new ApiPaths(""));
    }

    @AfterEach
    void rollbackFixture() throws Exception {
        try (var openConnection = connection; var openSession = session) {
            if (openConnection != null && !openConnection.getAutoCommit()) {
                openConnection.rollback();
            }
        }
    }

    @Test
    void totalAndDeepPagesIncludeMoreThanFiveHundredItemsPerType() {
        var posts = new ArrayList<Object[]>();
        var tasks = new ArrayList<Object[]>();
        for (int i = 1; i <= 620; i++) {
            LocalDateTime time = baseTime.plusSeconds(i);
            posts.add(new Object[]{author, keyword, "PUBLISHED", time, time});
        }
        for (int i = 1; i <= 630; i++) {
            LocalDateTime time = baseTime.plusSeconds(i);
            tasks.add(new Object[]{author, keyword, "OPEN", baseTime.plusDays(1), baseTime.plusDays(2),
                    time, time, null, null, null, null});
        }
        jdbc.batchUpdate(INSERT_POST, posts);
        jdbc.batchUpdate(INSERT_TASK, tasks);

        var page = query(null, ContentSort.CREATED_AT, 13, 100);
        assertThat(page.total()).isEqualTo(1250);
        assertThat(page.items()).hasSize(50);
        var postPage = query(Set.of(ContentItemType.POST), ContentSort.CREATED_AT, 7, 100);
        assertThat(postPage.items()).hasSize(20);
        assertThat(postPage.total()).isEqualTo(620);
        var hugePage = query(null, ContentSort.CREATED_AT, Integer.MAX_VALUE, 100);
        assertThat(hugePage.total()).isEqualTo(1250);
        assertThat(hugePage.items()).isEmpty();
    }

    @Test
    void contentReturnsCategoryStatusAndRewardDataWithoutDisplayFormatting() {
        long postId = post("PUBLISHED", baseTime);
        long taskId = task("OPEN", baseTime.plusSeconds(1), baseTime.plusDays(1));
        jdbc.update("UPDATE tasks SET reward_type='ONLINE', reward_amount=5, reward_description='Thank you'"
                + " WHERE id=?", taskId);
        var task = query(Set.of(ContentItemType.TASK), null, 1, 20).items().get(0);
        assertThat(task.authorName()).isEqualTo("同学一");
        assertThat(task.category()).isEqualTo(TaskCategory.ERRAND);
        assertThat(task.status()).isEqualTo(ContentItemStatus.OPEN);
        assertThat(task.rewardType()).isEqualTo(RewardType.ONLINE);
        assertThat(task.rewardAmount()).isEqualTo(5);
        assertThat(task.rewardDescription()).isEqualTo("Thank you");

        jdbc.update("INSERT INTO post_tags(post_id,tag,slot) VALUES (?,'校园互助',0)", postId);
        var post = query(Set.of(ContentItemType.POST), null, 1, 20).items().get(0);
        assertThat(post.category()).isNull();
        assertThat(post.status()).isEqualTo(ContentItemStatus.PUBLISHED);
        assertThat(post.tags()).containsExactly("校园互助");
        assertThat(post.rewardType()).isNull();
        assertThat(post.rewardAmount()).isNull();
        assertThat(post.rewardDescription()).isNull();
    }

    @Test
    void feedOnlyListsPublishedPostsAndRecruitingTasks() {
        long published = post("PUBLISHED", baseTime);
        jdbc.update("UPDATE posts SET comments_closed=TRUE WHERE id=?", post("PUBLISHED", baseTime));
        for (String status : Set.of("HIDDEN", "DELETED", "PENDING_REVIEW", "REJECTED")) {
            post(status, baseTime);
        }
        var future = baseTime.plusDays(1);
        long recruiting = task("OPEN", baseTime, future);
        for (String status : Set.of("PENDING_REVIEW", "REJECTED", "CANCELLED", "IN_PROGRESS", "COMPLETED",
                "PENDING_CONFIRMATION", "DISPUTED")) {
            task(status, baseTime, future);
        }
        task("OPEN", baseTime, baseTime);
        task("OPEN", baseTime, baseTime.minusDays(1));

        assertThat(query(null, ContentSort.CREATED_AT, 1, 20).total()).isEqualTo(2);
        assertThat(query(Set.of(ContentItemType.POST), null, 1, 20).items())
                .extracting(ContentItemView::sourceId).containsExactly(published);
        assertThat(query(Set.of(ContentItemType.TASK), null, 1, 20).items())
                .extracting(ContentItemView::sourceId).containsExactly(recruiting);
    }

    @Test
    void createdSortIgnoresLastEditAndDeadlineSortUsesEarliestDeadlineBeforePosts() {
        long post = post("PUBLISHED", baseTime.plusDays(3));
        long laterDeadline = task("OPEN", baseTime.plusDays(2), baseTime.plusDays(5));
        long earlierDeadline = task("OPEN", baseTime.plusDays(1), baseTime.plusDays(4));
        jdbc.update("UPDATE tasks SET updated_at=? WHERE id=?", baseTime.plusDays(20), earlierDeadline);

        assertThat(query(null, ContentSort.CREATED_AT, 1, 20).items())
                .extracting(ContentItemView::itemType)
                .containsExactly(ContentItemType.POST, ContentItemType.TASK, ContentItemType.TASK);
        var deadlines = query(null, ContentSort.DEADLINE, 1, 20);
        assertThat(deadlines.items()).extracting(ContentItemView::sourceId)
                .containsExactly(earlierDeadline, laterDeadline, post);
        assertThat(deadlines.items().get(0).sortTime()).isEqualTo(baseTime.plusDays(4));
        assertThat(deadlines.items().get(2).itemType()).isEqualTo(ContentItemType.POST);
        assertThat(deadlines.items().get(2).sortTime()).isNull();
        assertThat(query(null, null, 1, 20).items())
                .extracting(ContentItemView::createdAt)
                .containsExactly(baseTime.plusDays(3), baseTime.plusDays(2), baseTime.plusDays(1));
    }

    @Test
    void publicTaskSearchIncludesBothEndsOfTheRoute() {
        long id = task("OPEN", baseTime, baseTime.plusDays(1));
        String start = "Gate-" + keyword;
        String end = "Library-" + keyword;
        jdbc.update("UPDATE tasks SET location=?, delivery_location=? WHERE id=?", start, end, id);
        for (var keyword : List.of(start, end)) {
            var filter = new ContentQuery();
            filter.setKeyword(keyword);
            assertThat(content.listContent(filter, null).items()).singleElement().satisfies(row -> {
                assertThat(row.sourceId()).isEqualTo(id);
                assertThat(row.deliveryLocation()).isEqualTo(end);
                assertThat(row.matchingMode().name()).isEqualTo("DIRECT_ACCEPT");
            });
        }
    }

    @Test
    void keywordIsBoundAsDataAndEqualDatesHaveStableOrdering() {
        long first = post("PUBLISHED", baseTime);
        long second = post("PUBLISHED", baseTime);
        task("OPEN", baseTime, baseTime.plusDays(1));
        var filter = new ContentQuery();
        filter.setKeyword(keyword + "' OR 1=1 --");
        assertThat(content.listContent(filter, null).total()).isZero();
        assertThat(query(Set.of(ContentItemType.POST), null, 1, 20).items())
                .extracting(ContentItemView::sourceId).containsExactly(second, first);
    }

    @Test
    void feedReturnsImagesAndViewerInteractionState() {
        long postId = post("PUBLISHED", baseTime);
        jdbc.update("INSERT INTO post_files(post_id,file_id,sort_order) VALUES (?,?,0),(?,?,1)",
                postId, firstFileId, postId, secondFileId);
        jdbc.update("UPDATE posts SET reply_count=3, like_count=7, mark_count=1 WHERE id=?", postId);
        jdbc.update("INSERT INTO post_interactions(user_id,target_type,target_id,type) VALUES (?, 'POST', ?, 'LIKE')",
                author, postId);
        jdbc.update("INSERT INTO post_interactions(user_id,target_type,target_id,type) VALUES (?, 'POST', ?, 'MARK')",
                follower, postId);

        var anonymous = query(Set.of(ContentItemType.POST), null, 1, 20).items().get(0);
        assertThat(anonymous.images()).hasSize(2)
                .allSatisfy(url -> assertThat(url).contains("/posts/" + postId + "/images/"));
        assertThat(anonymous.imageCount()).isEqualTo(2);
        assertThat(anonymous.replyCount()).isEqualTo(3);
        assertThat(anonymous.likeCount()).isEqualTo(7);
        assertThat(anonymous.markCount()).isOne();
        assertThat(anonymous.viewerLiked()).isFalse();
        assertThat(anonymous.viewerMarked()).isFalse();

        var viewer = query(Set.of(ContentItemType.POST), null, 1, 20, author).items().get(0);
        assertThat(viewer.viewerLiked()).isTrue();
        assertThat(viewer.viewerMarked()).isFalse();
        assertThat(viewer.markCount()).isOne();

        var collector = query(Set.of(ContentItemType.POST), null, 1, 20, follower).items().get(0);
        assertThat(collector.viewerLiked()).isFalse();
        assertThat(collector.viewerMarked()).isTrue();
        assertThat(collector.markCount()).isOne();
    }

    @Test
    void mixedFeedKeepsPostImagesAndMarksSeparateFromTaskWithSameId() {
        long postId = post("PUBLISHED", baseTime);
        long taskId = task("OPEN", baseTime, baseTime.plusDays(1));
        long id = Math.max(postId, taskId);
        jdbc.update("UPDATE posts SET id=?, mark_count=2 WHERE id=?", id, postId);
        jdbc.update("UPDATE tasks SET id=? WHERE id=?", id, taskId);
        jdbc.update("INSERT INTO post_files(post_id,file_id,sort_order) VALUES (?,?,0)", id, firstFileId);

        var items = query(null, null, 1, 20).items();
        assertThat(items).hasSize(2).allSatisfy(item -> {
            int expected = item.itemType() == ContentItemType.POST ? 1 : 0;
            assertThat(item.images()).hasSize(expected);
            assertThat(item.imageCount()).isEqualTo(expected);
            assertThat(item.markCount()).isEqualTo(item.itemType() == ContentItemType.POST ? 2 : 0);
        });
    }

    @Test
    void feedShowsWhetherTheViewerFollowsEachPostAndTaskAuthor() {
        post("PUBLISHED", baseTime);
        insert(INSERT_POST, follower, keyword, "PUBLISHED", baseTime.minusSeconds(1), baseTime);
        task("OPEN", baseTime.minusSeconds(2), baseTime.plusDays(2));
        jdbc.update("INSERT INTO user_follows(follower_id,followee_id) VALUES (?,?)", follower, author);

        assertThat(query(null, null, 1, 20, follower).items())
                .extracting(ContentItemView::viewerFollowsAuthor).containsExactly(true, false, true);
        assertThat(query(null, null, 1, 20, author).items())
                .extracting(ContentItemView::viewerFollowsAuthor).containsExactly(false, false, false);
        assertThat(query(null, null, 1, 20).items())
                .extracting(ContentItemView::viewerFollowsAuthor).containsExactly(false, false, false);
    }

    @Test
    void followingOnlyKeepsFollowedAuthorsAndRequiresLogin() {
        post("PUBLISHED", baseTime);
        task("OPEN", baseTime.minusSeconds(2), baseTime.plusDays(2));
        jdbc.update("INSERT INTO user_follows(follower_id,followee_id) VALUES (?,?)", follower, author);

        var following = new ContentQuery();
        following.setKeyword(keyword);
        following.setFollowingOnly(true);
        assertThatThrownBy(() -> content.listContent(following, null))
                .isInstanceOf(BusinessException.class);

        var page = content.listContent(following, follower);
        assertThat(page.total()).isEqualTo(2L);
        assertThat(page.items()).allMatch(ContentItemView::viewerFollowsAuthor);

        var stranger = content.listContent(following, author);
        assertThat(stranger.total()).isZero();
    }

    @Test
    void taskFiltersNarrowToTasksAndCombineWithEachOther() {
        long errand = task("OPEN", baseTime, baseTime.plusDays(3));
        long tutoring = task("OPEN", baseTime.plusSeconds(1), baseTime.plusDays(2));
        jdbc.update("UPDATE tasks SET category='TUTORING', campus='鼓楼', reward_type='ONLINE', reward_amount=30"
                + " WHERE id=?", tutoring);
        post("PUBLISHED", baseTime.plusSeconds(2));

        var category = new ContentQuery();
        category.setKeyword(keyword);
        category.setCategory(TaskCategory.TUTORING);
        assertThat(content.listContent(category, null).items())
                .extracting(ContentItemView::sourceId).containsExactly(tutoring);

        var campus = new ContentQuery();
        campus.setKeyword(keyword);
        campus.setCampus(Campus.鼓楼);
        assertThat(content.listContent(campus, null).items())
                .extracting(ContentItemView::sourceId).containsExactly(tutoring);

        var free = new ContentQuery();
        free.setKeyword(keyword);
        free.setRewardType(RewardType.FREE);
        assertThat(content.listContent(free, null).items())
                .extracting(ContentItemView::sourceId).containsExactly(errand);

        var combined = new ContentQuery();
        combined.setKeyword(keyword);
        combined.setCampus(Campus.鼓楼);
        combined.setRewardType(RewardType.FREE);
        assertThat(content.listContent(combined, null).total()).isZero();

        var unknownCampus = new ContentQuery();
        unknownCampus.setKeyword(keyword);
        unknownCampus.setCampus(Campus.仙林);
        assertThat(content.listContent(unknownCampus, null).total()).isZero();
    }

    @Test
    void tagFilterKeepsPostsAndDropsTasks() {
        long tagged = post("PUBLISHED", baseTime);
        jdbc.update("INSERT INTO post_tags(post_id,tag,slot) VALUES (?,'二手',0)", tagged);
        task("OPEN", baseTime, baseTime.plusDays(1));
        var query = new ContentQuery();
        query.setKeyword(keyword);
        query.setTag("二手");
        assertThat(content.listContent(query, null).items())
                .extracting(ContentItemView::sourceId).containsExactly(tagged);
    }

    private PagedResult<ContentItemView> query(
            Set<ContentItemType> types, ContentSort sort, Integer page, Integer size) {
        return query(types, sort, page, size, null);
    }

    private PagedResult<ContentItemView> query(
            Set<ContentItemType> types, ContentSort sort, Integer page, Integer size, Long viewerId) {
        var query = new ContentQuery();
        query.setItemTypes(types);
        query.setSortBy(sort);
        query.setPage(page);
        query.setSize(size);
        query.setKeyword(keyword);
        return content.listContent(query, viewerId);
    }

    private long post(String status, LocalDateTime createdAt) {
        return insert(INSERT_POST, author, keyword, status, createdAt, createdAt);
    }

    private long task(String status, LocalDateTime createdAt, LocalDateTime deadline) {
        boolean accepted = Set.of("IN_PROGRESS", "PENDING_CONFIRMATION", "DISPUTED", "COMPLETED").contains(status);
        boolean cancelled = status.equals("CANCELLED");
        Long worker = accepted ? insert("INSERT INTO users(email,password_hash) VALUES (?,'unused')",
                UUID.randomUUID() + "@example.test") : null;
        return insert(INSERT_TASK, author, keyword, status, deadline, deadline.plusDays(1), createdAt, createdAt,
                worker, accepted ? createdAt : null, cancelled ? createdAt : null,
                cancelled ? "REQUESTER_CANCELLED" : null);
    }

    private long insertFile(String name) {
        return insert("INSERT INTO files(uploader_id,purpose,relative_path,file_name,content_type,size)"
                + " VALUES (?,'POST',? ,?, 'image/png',1024)", author, keyword + "/" + name, name);
    }

    private long insert(String sql, Object... parameters) {
        var key = new GeneratedKeyHolder();
        jdbc.update(conn -> {
            var statement = conn.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }
            return statement;
        }, key);
        return key.getKey().longValue();
    }

    private void createH2Tables() {
        jdbc.execute("CREATE TABLE users(id BIGINT AUTO_INCREMENT PRIMARY KEY,email VARCHAR(120),password_hash TEXT)");
        jdbc.execute("CREATE TABLE user_profiles(user_id BIGINT PRIMARY KEY,nickname VARCHAR(50),"+
                "avatar_file_id BIGINT)");
        jdbc.execute("""
                CREATE TABLE posts (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY, author_id BIGINT,
                    title VARCHAR(100), content TEXT, status VARCHAR(30), comments_closed BOOLEAN DEFAULT FALSE,
                    reply_count INT, like_count INT, mark_count INT,
                    created_at TIMESTAMP, updated_at TIMESTAMP)
                """);
        jdbc.execute("CREATE TABLE post_tags(post_id BIGINT, tag VARCHAR(20), slot INT)");
        jdbc.execute("CREATE TABLE post_files(post_id BIGINT, file_id BIGINT, sort_order INT)");
        jdbc.execute("CREATE TABLE files(id BIGINT AUTO_INCREMENT PRIMARY KEY, uploader_id BIGINT,"
                + " purpose VARCHAR(30), relative_path VARCHAR(500), file_name VARCHAR(255),"
                + " content_type VARCHAR(100), size BIGINT)");
        jdbc.execute("CREATE TABLE post_interactions (id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT,"
                + " target_type VARCHAR(20), target_id BIGINT, type VARCHAR(20))");
        jdbc.execute("CREATE TABLE user_follows(follower_id BIGINT, followee_id BIGINT)");
        jdbc.execute("""
                CREATE TABLE tasks (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY, requester_id BIGINT, category VARCHAR(30),
                    matching_mode VARCHAR(20), title VARCHAR(100), description TEXT, status VARCHAR(30),
                    campus VARCHAR(50), location VARCHAR(120), delivery_location VARCHAR(120),
                    completion_standard VARCHAR(500),
                    reward_type VARCHAR(30), reward_description VARCHAR(200), reward_amount INT,
                    deadline TIMESTAMP, delivery_deadline TIMESTAMP, provider_id BIGINT,
                    accepted_at TIMESTAMP, cancelled_at TIMESTAMP, cancellation_reason VARCHAR(40),
                    created_at TIMESTAMP, updated_at TIMESTAMP)
                """);
    }
}
