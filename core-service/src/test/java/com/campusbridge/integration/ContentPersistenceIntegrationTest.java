package com.campusbridge.integration;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.campusbridge.account.dto.view.VerificationDetail;
import com.campusbridge.account.entity.CampusVerification;
import com.campusbridge.account.entity.UserProfile;
import com.campusbridge.account.enums.VerificationStatus;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.mapper.UserProfileMapper;
import com.campusbridge.account.security.IdentityCipher;
import com.campusbridge.account.service.impl.VerificationServiceImpl;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.enums.PostInteractionType;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.mapper.PostFileMapper;
import com.campusbridge.community.mapper.PostInteractionMapper;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import com.campusbridge.community.service.impl.InteractionServiceImpl;
import com.campusbridge.community.service.impl.ReplyServiceImpl;
import com.campusbridge.config.MybatisPlusConfig;
import com.campusbridge.config.TimeFieldFillHandler;
import com.campusbridge.dashboard.dto.view.DashboardSummary;
import com.campusbridge.dashboard.dto.view.DashboardTodo;
import com.campusbridge.dashboard.dto.view.DashboardTrend;
import com.campusbridge.dashboard.dto.view.ReportStatusCount;
import com.campusbridge.dashboard.dto.view.ReportTargetCount;
import com.campusbridge.dashboard.dto.view.TaskStatusCount;
import com.campusbridge.dashboard.enums.DashboardTodoType;
import com.campusbridge.dashboard.mapper.AdminDashboardMapper;
import com.campusbridge.dashboard.service.impl.AdminDashboardServiceImpl;
import com.campusbridge.file.service.FileService;
import com.campusbridge.governance.enums.ReportState;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.enums.NotificationCategory;
import com.campusbridge.notification.mapper.NotificationMapper;
import com.campusbridge.task.enums.TaskStatus;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;

/** Runs the checked-in schema and MyBatis SQL against an explicitly selected disposable MySQL database. */
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_MYSQL_TEST_URL", matches = ".+")
class ContentPersistenceIntegrationTest {
    private static DriverManagerDataSource dataSource;
    private static SqlSessionFactory sessions;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void initializeDatabase() throws Exception {
        dataSource = new DriverManagerDataSource(
                System.getenv("CAMPUSBRIDGE_MYSQL_TEST_URL"),
                System.getenv().getOrDefault("CAMPUSBRIDGE_MYSQL_TEST_USER", "root"),
                System.getenv().getOrDefault("CAMPUSBRIDGE_MYSQL_TEST_PASSWORD", ""));
        jdbc = new JdbcTemplate(dataSource);
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class))
                .matches("campusbridge(?:_[a-z0-9]+)?_content_test");
        Flyway flyway = Flyway.configure().dataSource(dataSource).createSchemas(false).cleanDisabled(false).load();
        flyway.clean();
        flyway.migrate();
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
        factory.setPlugins(new MybatisPlusConfig().mybatisPlusInterceptor());
        sessions = factory.getObject();
        for (String module : List.of("account", "chat", "community", "dashboard", "discovery",
                "file", "governance", "notification", "review", "task")) {
            sessions.getConfiguration().addMappers("com.campusbridge." + module + ".mapper");
        }
    }

    @BeforeEach
    void seedRows() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            connection.createStatement().execute("SET FOREIGN_KEY_CHECKS=0");
            for (String table : new String[]{"post_files", "completion_proof_files", "files",
                    "post_interactions", "replies", "post_tags", "posts",
                    "reports", "campus_verifications", "notifications", "messages", "conversations",
                    "user_blocks", "user_profiles", "users"}) {
                connection.createStatement().execute("TRUNCATE TABLE " + table);
            }
            connection.createStatement().execute("SET FOREIGN_KEY_CHECKS=1");
        }
        jdbc.update("INSERT INTO users(id,email,password_hash) VALUES "
                + "(1,'a@example.test','unused'),(2,'b@example.test','unused')");
        jdbc.update("INSERT INTO posts(id,author_id,title,content,status) "
                + "VALUES(10,1,'Original','Body','PUBLISHED')");
    }

    @Test
    void postTagConstraintsEnforceDistinctTagsAndFiveSlots() {
        String insert = "INSERT INTO post_tags(post_id,tag,slot) VALUES(10,?,?)";
        jdbc.update(insert, "学习", 0);
        assertThatThrownBy(() -> jdbc.update(insert, "学习", 1)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(insert, "活动", 0)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(insert, "活动", 5))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_post_tags_slot");
        assertThatThrownBy(() -> jdbc.update(insert, "", 1))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_post_tags_text");
    }

    @Test
    void dashboardAggregatesSummaryTrendsDistributionsAndTodos() {
        LocalDate today = LocalDate.now();
        LocalDateTime firstDay = today.minusDays(2).atTime(12, 0);
        LocalDateTime lastDay = today.atTime(12, 0);
        var transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        transaction.executeWithoutResult(status -> {
            status.setRollbackOnly();
            seedDashboardRows(jdbc, firstDay, lastDay);
            var dashboard = new AdminDashboardServiceImpl(new SqlSessionTemplate(sessions)
                    .getMapper(AdminDashboardMapper.class));

            var summary = dashboard.getSummary();
            assertThat(summary.updatedAt()).isNotNull();
            assertThat(summary).isEqualTo(new DashboardSummary(
                    2L, 1L, 4L, 2L, 1L, 2L, 1L, 2L, 3L, 1L, summary.updatedAt()));
            var day = DateTimeFormatter.ofPattern("MM-dd");
            assertThat(dashboard.getTrends(3)).isEqualTo(new DashboardTrend(
                    List.of(today.minusDays(2).format(day), today.minusDays(1).format(day), today.format(day)),
                    List.of(1L, 0L, 1L), List.of(2L, 0L, 1L), List.of(1L, 0L, 1L)));
            assertThat(dashboard.getTaskStatusStats()).containsExactlyInAnyOrder(
                    new TaskStatusCount(TaskStatus.OPEN, 1L), new TaskStatusCount(TaskStatus.DISPUTED, 1L),
                    new TaskStatusCount(TaskStatus.COMPLETED, 1L), new TaskStatusCount(TaskStatus.CANCELLED, 1L));
            assertThat(dashboard.getReportStatusStats()).containsExactlyInAnyOrder(
                    new ReportStatusCount(ReportState.PENDING, 2L), new ReportStatusCount(ReportState.DISMISSED, 1L));
            assertThat(dashboard.getReportTargetTypeStats()).containsExactlyInAnyOrder(
                    new ReportTargetCount(ReportTarget.POST, 1L), new ReportTargetCount(ReportTarget.TASK, 2L));
            assertThat(dashboard.getTodos()).extracting(DashboardTodo::type, DashboardTodo::count)
                    .containsExactlyInAnyOrder(
                            tuple(DashboardTodoType.VERIFICATION, 1L), tuple(DashboardTodoType.REPORT, 2L),
                            tuple(DashboardTodoType.CONTENT_REVIEW, 3L), tuple(DashboardTodoType.DISPUTED_TASK, 1L));
        });
    }

    private void seedDashboardRows(JdbcTemplate db, LocalDateTime firstDay, LocalDateTime lastDay) {
        db.update("UPDATE users SET created_at=? WHERE id=1", firstDay);
        db.update("UPDATE users SET created_at=? WHERE id=2", lastDay);
        db.update("UPDATE posts SET created_at=? WHERE id=10", firstDay);
        db.update("""
                INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at)
                VALUES (11,1,'Closed','Body','PUBLISHED',TRUE,?), (12,1,'Deleted','Body','DELETED',FALSE,?)
                """, lastDay, lastDay);
        db.update("""
                INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,deadline,
                    delivery_deadline,reward_type,completion_standard,status,created_at,
                    provider_id,accepted_at,cancelled_at,cancellation_reason)
                VALUES (20,1,'ERRAND','DIRECT_ACCEPT','Open','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver','OPEN',?,NULL,NULL,NULL,NULL),
                    (21,1,'ERRAND','DIRECT_ACCEPT','Active','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',
                        'DISPUTED',?,2,NOW(),NULL,NULL),
                    (22,1,'ERRAND','DIRECT_ACCEPT','Done','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver','COMPLETED',?,2,NOW(),NULL,NULL),
                    (23,1,'ERRAND','DIRECT_ACCEPT','Closed','Body','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',
                        'CANCELLED',?,NULL,NULL,NOW(),'REQUESTER_CANCELLED')
                """, firstDay, firstDay, lastDay, firstDay.minusDays(1));
        db.update("""
                INSERT INTO task_disputes(task_id,initiator_id,initiator_role,reason,status)
                VALUES (21,1,'REQUESTER','Test','OPEN'), (22,1,'REQUESTER','Test','RESOLVED')
                """);
        db.update("""
                INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size)
                VALUES (40,1,'VERIFICATION','dashboard-proof.png','proof.png','image/png',1)
                """);
        db.update("""
                INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,student_number_hash,
                    school,evidence_file_id,status)
                VALUES (1,'fixture','fixture',SHA2('dashboard-1',256),'School',40,'VERIFIED'),
                    (1,'fixture','fixture',SHA2('dashboard-2',256),'School',40,'REJECTED'),
                    (2,'fixture','fixture',SHA2('dashboard-3',256),'School',40,'PENDING')
                """);
        db.update("""
                INSERT INTO reports(reporter_id,target_type,target_id,reason,description,evidence_snapshot,status)
                VALUES (2,'POST',10,'Test','Check the post',JSON_OBJECT(),'PENDING'),
                    (2,'TASK',20,'Test','Check the task',JSON_OBJECT(),'PENDING'),
                    (2,'TASK',23,'Test','Check the task',JSON_OBJECT(),'DISMISSED')
                """);
        db.update("""
                INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason,status)
                VALUES ('POST',10,1,JSON_OBJECT(),'Test','APPROVED'), ('POST',10,1,JSON_OBJECT(),'Test','PENDING'),
                    ('POST',11,1,JSON_OBJECT(),'Test','PENDING'), ('TASK',20,1,JSON_OBJECT(),'Test','PENDING')
                """);
    }

    @Test
    void publicQueriesExcludePrivatePostStates() {
        jdbc.update("INSERT INTO posts(id,author_id,title,content,status) "
                + "VALUES(11,1,'Hidden','Body','HIDDEN'),"
                + "(12,1,'Pending','Body','PENDING_REVIEW')");
        try (SqlSession session = sessions.openSession(true)) {
            PostMapper mapper = session.getMapper(PostMapper.class);
            var page = mapper.selectWithFilters(new Page<>(1, 20), null, null, null);
            assertThat(page.getRecords()).extracting(PostView.Row::id).containsExactly(10L);
            assertThat(page.getTotal()).isEqualTo(1);
            assertThat(mapper.selectWithFilters(new Page<>(1, 20), null, PostStatus.HIDDEN,
                    null).getRecords()).isEmpty();
        }
    }

    @Test
    void postAndReplyFiltersKeepPageTotalsConsistent() {
        jdbc.update("INSERT INTO posts(id,author_id,title,content,status) "
                + "VALUES(11,1,'Parcel question','Body','PUBLISHED'),"
                + "(12,1,'Parcel delivery','Body','PUBLISHED'),"
                + "(13,1,'Parcel pending','Body','PENDING_REVIEW'),"
                + "(14,1,'Other question','Body','PUBLISHED')");
        jdbc.update("INSERT INTO post_tags VALUES (11,'快递',0),(11,'校园',1),(12,'快递',0),(13,'快递',0)");
        jdbc.update("INSERT INTO replies(post_id,author_id,content,created_at) "
                + "VALUES(11,2,'First reply','2026-01-01 10:00:00'),"
                + "(11,2,'Second reply','2026-01-01 11:00:00'),"
                + "(12,2,'Latest reply','2026-01-01 12:00:00'),"
                + "(13,2,'Pending reply','2026-01-01 13:00:00')");
        try (SqlSession session = sessions.openSession(true)) {
            PostMapper mapper = session.getMapper(PostMapper.class);
            var posts = mapper.selectWithFilters(new Page<>(2, 1), "快递",
                    PostStatus.PUBLISHED, "Parcel");
            assertThat(posts.getRecords()).hasSize(1);
            assertThat(posts.getTotal()).isEqualTo(2);
            var replied = mapper.selectRepliedByUser(new Page<>(1, 20), 2L, "快递",
                    PostStatus.PUBLISHED, "Parcel");
            assertThat(replied.getRecords()).extracting(PostView.Row::id).containsExactly(12L, 11L);
            assertThat(replied.getTotal()).isEqualTo(2);
            assertThat(replied.getRecords().get(1).tags()).containsExactlyInAnyOrder("快递", "校园");
            var missing = mapper.selectRepliedByUser(new Page<>(1, 20), 2L, "快递",
                    PostStatus.PUBLISHED, "missing");
            assertThat(missing.getRecords()).isEmpty();
            assertThat(missing.getTotal()).isZero();
            var beyondLastPage = mapper.selectRepliedByUser(
                    new Page<>(3, 1), 2L, "快递", PostStatus.PUBLISHED, "Parcel");
            assertThat(beyondLastPage.getRecords()).isEmpty();
            assertThat(beyondLastPage.getTotal()).isEqualTo(2);
            assertThat(beyondLastPage.getCurrent()).isEqualTo(3);
        }
    }

    @Test
    void editingPostPreservesConcurrentCountersAndRejectsChangedStatus() {
        try (SqlSession session = sessions.openSession(true)) {
            PostMapper mapper = session.getMapper(PostMapper.class);
            Post old = mapper.selectById(10L);
            jdbc.update("UPDATE posts SET like_count=8,reply_count=4 WHERE id=10");
            old.setTitle("Edited");
            assertThat(mapper.updateContent(old, PostStatus.PUBLISHED)).isEqualTo(1);
            assertThat(mapper.selectDetailById(10L).likeCount()).isEqualTo(8);
            assertThat(mapper.selectDetailById(10L).replyCount()).isEqualTo(4);
            jdbc.update("UPDATE posts SET status='DELETED' WHERE id=10");
            assertThat(mapper.updateContent(old, PostStatus.PUBLISHED)).isZero();
        }
    }

    @Test
    void concurrentCounterUpdatesDoNotLoseRepliesOrLikes() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> incrementCounters(start));
            Future<?> second = executor.submit(() -> incrementCounters(start));
            start.countDown();
            first.get();
            second.get();
        } finally {
            executor.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT reply_count FROM posts WHERE id=10", Integer.class)).isEqualTo(40);
        assertThat(jdbc.queryForObject("SELECT like_count FROM posts WHERE id=10", Integer.class)).isEqualTo(40);
    }

    private void incrementCounters(CountDownLatch start) {
        try {
            start.await();
            try (SqlSession session = sessions.openSession(true)) {
                PostMapper mapper = session.getMapper(PostMapper.class);
                for (int i = 0; i < 20; i++) {
                    assertThat(mapper.incrementReplyCount(10L)).isEqualTo(1);
                    assertThat(mapper.adjustInteractionCount(10L, PostInteractionType.LIKE, 1)).isEqualTo(1);
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    @Test
    void simultaneousReplyCreationAvoidsParentForeignKeyLockUpgrade() throws Exception {
        SqlSessionTemplate template = new SqlSessionTemplate(sessions);
        ReplyServiceImpl service = new ReplyServiceImpl(
                template.getMapper(ReplyMapper.class), template.getMapper(PostMapper.class),
                mock(ApplicationEventPublisher.class), new ContentChecker(), new ApiPaths("/api/v1"));
        TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> createReplies(start, transaction, service, 1L));
            Future<?> second = executor.submit(() -> createReplies(start, transaction, service, 2L));
            start.countDown();
            first.get();
            second.get();
        } finally {
            executor.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT reply_count FROM posts WHERE id=10", Integer.class)).isEqualTo(20);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM replies WHERE post_id=10", Integer.class)).isEqualTo(20);
    }

    @Test
    void concurrentReplyLikesFromOneUserCreateOneInteractionAndIncrementOnce() throws Exception {
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content) VALUES(20,10,2,'Reply')");
        SqlSessionTemplate template = new SqlSessionTemplate(sessions);
        var service = new InteractionServiceImpl(template.getMapper(PostInteractionMapper.class),
                template.getMapper(PostMapper.class), template.getMapper(ReplyMapper.class),
                mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
        var transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(() -> raceReplyLike(start, transaction, service));
            Future<Boolean> second = pool.submit(() -> raceReplyLike(start, transaction, service));
            start.countDown();
            assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT like_count FROM replies WHERE id=20", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM post_interactions WHERE target_type='REPLY'",
                Integer.class)).isEqualTo(1);
        transaction.executeWithoutResult(status -> service.unlikeReply(1L, 10L, 20L));
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> service.unlikeReply(1L, 10L, 20L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
        assertThat(jdbc.queryForObject("SELECT like_count FROM replies WHERE id=20", Integer.class)).isZero();
    }

    private boolean raceReplyLike(CountDownLatch start, TransactionTemplate transaction,
                                  InteractionServiceImpl service) throws InterruptedException {
        assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();
        try {
            transaction.execute(status -> service.likeReply(1L, 10L, 20L));
            return true;
        } catch (BusinessException error) {
            assertThat(error.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_CONFLICT);
            return false;
        }
    }

    private void createReplies(
            CountDownLatch start, TransactionTemplate transaction, ReplyServiceImpl service, Long authorId) {
        try {
            start.await();
            for (int i = 0; i < 10; i++) {
                transaction.execute(status -> {
                    var request = new CreateReplyRequest(null, "Reply");
                    return service.createReply(authorId, 10L, request);
                });
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    @Test
    void pendingVerificationUpdatesClearOptionalFieldsAndDeleteOnlyPendingRows() {
        verificationFile();
        jdbc.update("INSERT INTO campus_verifications(id,user_id,student_number_hash,evidence_file_id,real_name_cipher,"
                + "student_number_cipher,school,department,reject_reason,status) "
                + "VALUES(1,1,'123',99,'Name','12345678','Campus','Old department',"
                + "'Old reason','PENDING')");
        try (SqlSession session = sessions.openSession(true)) {
            CampusVerificationMapper mapper = session.getMapper(CampusVerificationMapper.class);
            CampusVerification entity = mapper.selectById(1L);
            entity.setSchool("Updated campus");
            entity.setDepartment(null);
            entity.setRejectReason(null);
            assertThat(mapper.updatePending(entity)).isEqualTo(1);
            var updated = mapper.selectById(1L);
            assertThat(updated.getSchool()).isEqualTo("Updated campus");
            assertThat(updated.getDepartment()).isNull();
            assertThat(updated.getRejectReason()).isNull();
            assertThat(mapper.deletePendingById(1L)).isEqualTo(1);
            assertThat(mapper.selectById(1L)).isNull();
        }
    }

    @Test
    void lateVerificationReviewCannotOverwriteFinalDecision() {
        verificationFile();
        jdbc.update("INSERT INTO campus_verifications(id,user_id,student_number_hash,evidence_file_id,real_name_cipher,"
                + "student_number_cipher,school,status) "
                + "VALUES(1,1,'123',99,'Name','12345678','Campus','PENDING')");
        try (SqlSession session = sessions.openSession(true)) {
            CampusVerificationMapper mapper = session.getMapper(CampusVerificationMapper.class);
            CampusVerification earlier = mapper.selectById(1L);
            jdbc.update("UPDATE campus_verifications SET status='VERIFIED' WHERE id=1");
            earlier.setStatus(VerificationStatus.REJECTED);
            assertThat(mapper.updatePending(earlier)).isZero();
            assertThat(mapper.deletePendingById(1L)).isZero();
            assertThat(jdbc.queryForObject(
                    "SELECT status FROM campus_verifications WHERE id=1", String.class))
                    .isEqualTo("VERIFIED");
        }
    }

    @Test
    void replyPinningAndPostDeletionRespectActualForeignKeysAndEnums() {
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content) VALUES(20,10,2,'Reply')");
        try (SqlSession session = sessions.openSession(true)) {
            PostMapper posts = session.getMapper(PostMapper.class);
            InteractionServiceImpl service = new InteractionServiceImpl(
                    session.getMapper(PostInteractionMapper.class), posts, session.getMapper(ReplyMapper.class),
                    mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
            service.pinReply(1L, 10L, 20L);
            assertThat(jdbc.queryForObject("SELECT pinned_reply_id FROM posts WHERE id=10", Long.class))
                    .isEqualTo(20);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM post_interactions", Integer.class)).isZero();
            assertThat(posts.markDeletedById(10L)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM replies WHERE post_id=10", Integer.class))
                    .isEqualTo(1);
            assertThat(posts.selectWithFilters(new Page<>(1, 20), null, null, null).getRecords()).isEmpty();
        }
    }

    @Test
    void postImageReferencesPersistInOrderAndRejectDuplicates() {
        jdbc.update("INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size,created_at) "
                + "VALUES(1,1,'POST','post/one.png','one.png','image/png',1,NOW()),"
                + "(2,1,'POST','post/two.png','two.png','image/png',1,NOW())");
        try (SqlSession session = sessions.openSession(true)) {
            PostFileMapper mapper = session.getMapper(PostFileMapper.class);
            assertThat(mapper.insert(10L, 2L, 0)).isEqualTo(1);
            assertThat(mapper.insert(10L, 1L, 1)).isEqualTo(1);
            assertThat(mapper.selectFileIds(10L)).containsExactly(2L, 1L);
            assertThatThrownBy(() -> mapper.insert(10L, 1L, 2)).isInstanceOf(RuntimeException.class);
        }
    }

    @Test
    void generatedProfileIdAndNullableFieldsRoundTripThroughBaseMapper() {
        try (SqlSession session = sessions.openSession(true)) {
            UserProfileMapper profiles = session.getMapper(UserProfileMapper.class);
            UserProfile profile = new UserProfile();
            profile.setUserId(1L);
            profile.setNickname("Student");
            profile.setBio("Old bio");
            profile.setInterestTags(List.of("reading"));
            profile.setSkillTags(List.of("writing"));
            profile.setCreatedAt(LocalDateTime.now());
            profile.setUpdatedAt(LocalDateTime.now());
            assertThat(profiles.insert(profile)).isEqualTo(1);
            assertThat(profile.getId()).isPositive();

            UserProfile current = profiles.selectByUserId(1L);
            assertThat(current.getInterestTags()).containsExactly("reading");
            assertThat(current.getSkillTags()).containsExactly("writing");
            current.setBio(null);
            current.setInterestTags(null);
            assertThat(profiles.updateById(current)).isEqualTo(1);
            UserProfile updated = profiles.selectById(profile.getId());
            assertThat(updated.getNickname()).isEqualTo("Student");
            assertThat(updated.getBio()).isNull();
            assertThat(updated.getInterestTags()).isNull();
            assertThat(profiles.deleteById(profile.getId())).isEqualTo(1);
            assertThat(profiles.selectByUserId(1L)).isNull();
        }
    }

    @Test
    void authorViewAndEntityWritesUseIndependentModels() {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(1,'Student')");
        try (SqlSession session = sessions.openSession(true)) {
            PostMapper posts = session.getMapper(PostMapper.class);
            var view = posts.selectDetailById(10L);
            assertThat(view.authorName()).isEqualTo("Student");
            Post post = posts.selectById(10L);
            assertThat(post.getTitle()).isEqualTo("Original");
            post.setId(null);
            post.setTitle("Another post");
            assertThat(view.title()).isEqualTo("Original");
            assertThat(posts.insert(post)).isEqualTo(1);
            assertThat(post.getId()).isGreaterThan(10L);
            post.setTitle("Updated title");
            assertThat(posts.updateById(post)).isEqualTo(1);
            assertThat(posts.selectDetailById(post.getId()).authorName()).isEqualTo("Student");
            assertThat(posts.selectDetailById(post.getId()).title()).isEqualTo("Updated title");
        }
    }

    private void verificationFile() {
        jdbc.update("INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size)"
                + " VALUES(99,1,'VERIFICATION','fixture/card.png','card.png','image/png',1)");
    }

    @Test
    void verificationPaginationCountsOnlyPendingRowsAndKeepsEmptyPageTotal() {
        verificationFile();
        var cipher = new IdentityCipher("test-only");
        jdbc.update("INSERT INTO users(id,email,password_hash) VALUES (3,'c@example.test','unused')");
        for (int index = 1; index <= 3; index++) {
            String number = "12345" + index;
            jdbc.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                    + "student_number_hash,evidence_file_id,school,status,created_at) VALUES(?,?,?,?,99,'Campus',?,?)",
                    index, cipher.encrypt("row" + index), cipher.encrypt(number), cipher.index(number),
                    index == 3 ? "VERIFIED" : "PENDING", "2026-01-0" + index);
        }
        try (SqlSession session = sessions.openSession(true)) {
            VerificationServiceImpl service = new VerificationServiceImpl(
                    session.getMapper(CampusVerificationMapper.class), session.getMapper(UserMapper.class),
                    mock(FileService.class), cipher, mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
            var page = service.listPending(2, 1);
            assertThat(page.total()).isEqualTo(2);
            assertThat(page.items()).extracting(VerificationDetail::realName).containsExactly("row1");
            var beyondEnd = service.listPending(3, 1);
            assertThat(beyondEnd.items()).isEmpty();
            assertThat(beyondEnd.total()).isEqualTo(2);
        }
    }

    @Test
    void notificationPageUsesTwoSelectsAndRespectsThreadVisibility() throws Exception {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(1,'Author'),(2,'Reader')");
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content,status) VALUES(20,10,1,'Original','PUBLISHED')");
        for (int i = 1; i <= 25; i++) {
            jdbc.update("""
                    INSERT INTO replies(id,post_id,author_id,root_reply_id,parent_reply_id,content)
                    VALUES(?,10,2,20,20,'My comment')
                    """, i + 20);
        }
        jdbc.update("""
                INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,reply_id)
                SELECT 1,'POST_REPLY','New reply',content,'POST',post_id,author_id,id FROM replies WHERE author_id=2
                """);
        try (SqlSession session = sessions.openSession(true)) {
            var mapper = session.getMapper(NotificationMapper.class);
            var query = new NotificationQuery();
            query.setCategory(NotificationCategory.SOCIAL);
            query.setKeyword("Reader");
            long before = selectCount(session);
            var page = mapper.listForReceiver(Page.of(1, 20), 1L, query);
            assertThat(selectCount(session) - before).isEqualTo(2);
            assertThat(page.getTotal()).isEqualTo(25);
            assertThat(page.getRecords()).hasSize(20);
            var view = page.getRecords().get(0).toView(new ApiPaths("/api/v1"));
            assertThat(view.actor().nickname()).isEqualTo("Reader");
            assertThat(view.reply().parentContent()).isEqualTo("Original");
            assertThat(view.reply().canReply()).isTrue();
            jdbc.update("UPDATE posts SET comments_closed=TRUE WHERE id=10");
            assertThat(mapper.findForReceiver(1, view.id()).isCanReply()).isFalse();
            jdbc.update("UPDATE replies SET status='HIDDEN' WHERE id=20");
            session.clearCache();
            var hidden = mapper.findForReceiver(1, view.id()).toView(new ApiPaths("/api/v1"));
            assertThat(hidden.reply()).isNull();
            assertThat(hidden.content()).doesNotContain("My comment");
            query.setKeyword("My comment");
            assertThat(mapper.listForReceiver(Page.of(1, 20), 1, query).getTotal()).isZero();
        }
    }

    private long selectCount(SqlSession session) throws Exception {
        try (var statement = session.getConnection().createStatement();
             var result = statement.executeQuery("SHOW SESSION STATUS LIKE 'Com_select'")) {
            assertThat(result.next()).isTrue();
            return result.getLong(2);
        }
    }

    @Test
    void locatesNestedReplyAcrossBothPagesAndExcludesInvisibleRows() {
        for (int i = 1; i <= 22; i++) {
            jdbc.update("INSERT INTO replies(id,post_id,author_id,content) VALUES(?,10,1,'Root')", i);
            jdbc.update("""
                    INSERT INTO replies(id,post_id,author_id,root_reply_id,parent_reply_id,content)
                    VALUES(?,10,2,?,?, 'Child')
                    """, i + 22, i, i);
        }
        for (int i = 45; i <= 65; i++) {
            jdbc.update("""
                    INSERT INTO replies(id,post_id,author_id,root_reply_id,parent_reply_id,content)
                    VALUES(?,10,1,22,44,'More')
                    """, i);
        }
        jdbc.update("UPDATE replies SET status='DELETED' WHERE id IN (3,45)");
        try (SqlSession session = sessions.openSession(true)) {
            var replies = session.getMapper(ReplyMapper.class);
            var location = replies.locate(10, 65);
            assertThat(location.rootId()).isEqualTo(22);
            assertThat(location.rootOffset()).isEqualTo(20);
            assertThat(location.childOffset()).isEqualTo(20);
            assertThat(replies.locate(10, 22).childOffset()).isNull();
            assertThat(replies.locate(10, 25)).isNull();
            assertThat(replies.locate(11, 65)).isNull();
            jdbc.update("UPDATE posts SET status='HIDDEN' WHERE id=10");
            session.clearCache();
            assertThat(replies.locate(10, 65)).isNull();
        }
    }

    @Test
    void replyQueryMapsDisplayFieldsWithoutChangingEntities() {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(1,'Author'),(2,'Reader')");
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content,status) "
                + "VALUES(20,10,2,'Reply','PUBLISHED')");
        try (SqlSession session = sessions.openSession(true)) {
            ReplyMapper replies = session.getMapper(ReplyMapper.class);
            assertThat(replies.selectRoots(new Page<>(1, 20, false), 10L, null).getRecords())
                    .extracting(com.campusbridge.community.dto.view.ReplyView.Row::authorName)
                    .containsExactly("Reader");
            assertThat(replies.selectById(20L).getAuthorId()).isEqualTo(2L);
        }
    }
}
