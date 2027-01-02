package com.campusbridge.community;

import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.enums.PostInteractionType;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.mapper.PostInteractionMapper;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import com.campusbridge.community.service.impl.InteractionServiceImpl;
import com.campusbridge.community.service.impl.ReplyServiceImpl;
import com.campusbridge.support.ContentMySqlSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.jdbc.Sql;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static com.campusbridge.support.ConcurrentActions.runTogether;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@Sql(executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD, statements = {
    "DELETE FROM post_interactions", "DELETE FROM replies", "DELETE FROM posts", "DELETE FROM users"
})
class PostConcurrencyMySqlTest extends ContentMySqlSupport {
    @BeforeEach
    void createPost() {
        insertPost();
    }

    @Test
    void editingPostPreservesConcurrentCountersAndRejectsChangedStatus() {
        PostMapper mapper = session.getMapper(PostMapper.class);
        Post old = mapper.selectById(uid(10));
        jdbc.update("UPDATE posts SET like_count=8,reply_count=4 WHERE id=?", uid(10));
        old.setTitle("Edited");
        assertThat(mapper.updateContent(old, PostStatus.PUBLISHED)).isEqualTo(1);
        assertThat(mapper.selectDetailById(uid(10)).likeCount()).isEqualTo(8);
        assertThat(mapper.selectDetailById(uid(10)).replyCount()).isEqualTo(4);
        jdbc.update("UPDATE posts SET status='DELETED' WHERE id=?", uid(10));
        assertThat(mapper.updateContent(old, PostStatus.PUBLISHED)).isZero();
    }

    @Test
    void concurrentCounterUpdatesDoNotLoseRepliesOrLikes() throws Exception {
        runTogether(this::incrementCounters, this::incrementCounters);
        assertThat(jdbc.queryForObject("SELECT reply_count FROM posts WHERE id=?", Integer.class, uid(10)))
                .isEqualTo(40);
        assertThat(jdbc.queryForObject("SELECT like_count FROM posts WHERE id=?", Integer.class, uid(10)))
                .isEqualTo(40);
    }

    private void incrementCounters() {
        try (var worker = session.getSqlSessionFactory().openSession(true)) {
            PostMapper mapper = worker.getMapper(PostMapper.class);
            for (int i = 0; i < 20; i++) {
                assertThat(mapper.incrementReplyCount(uid(10))).isEqualTo(1);
                assertThat(mapper.adjustInteractionCount(uid(10), PostInteractionType.LIKE, 1)).isEqualTo(1);
            }
        }
    }

    @Test
    void simultaneousReplyCreationAvoidsParentForeignKeyLockUpgrade() throws Exception {
        ReplyServiceImpl service = new ReplyServiceImpl(
                session.getMapper(ReplyMapper.class), session.getMapper(PostMapper.class),
                mock(ApplicationEventPublisher.class), new ContentChecker(), new ApiPaths("/api/v1"));
        runTogether(() -> createReplies(service, uid(1)), () -> createReplies(service, uid(2)));
        assertThat(jdbc.queryForObject("SELECT reply_count FROM posts WHERE id=?", Integer.class, uid(10)))
                .isEqualTo(20);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM replies WHERE post_id=?", Integer.class, uid(10)))
                .isEqualTo(20);
    }

    @Test
    void concurrentReplyLikesFromOneUserCreateOneInteractionAndIncrementOnce() throws Exception {
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content) VALUES(?,?,?,'Reply')",
                uid(20), uid(10), uid(2));
        var service = new InteractionServiceImpl(session.getMapper(PostInteractionMapper.class),
                session.getMapper(PostMapper.class), session.getMapper(ReplyMapper.class),
                mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
        Runnable like = () -> transaction.execute(status -> service.likeReply(uid(1), uid(10), uid(20)));
        assertSingleWinner(like, like, ErrorCode.RESOURCE_CONFLICT);
        assertThat(jdbc.queryForObject("SELECT like_count FROM replies WHERE id=?", Integer.class, uid(20)))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM post_interactions WHERE target_type='REPLY'",
                Integer.class)).isEqualTo(1);
        transaction.executeWithoutResult(status -> service.unlikeReply(uid(1), uid(10), uid(20)));
        assertRejected(ErrorCode.INVALID_REQUEST,
                () -> transaction.executeWithoutResult(status -> service.unlikeReply(uid(1), uid(10), uid(20))));
        assertThat(jdbc.queryForObject("SELECT like_count FROM replies WHERE id=?", Integer.class, uid(20))).isZero();
    }

    private void createReplies(ReplyServiceImpl service, UUID authorId) {
        for (int i = 0; i < 10; i++) {
            transaction.execute(status -> {
                var request = new CreateReplyRequest(null, "Reply");
                return service.createReply(authorId, uid(10), request);
            });
        }
    }
}
