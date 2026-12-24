package com.campusbridge.community;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.mapper.PostFileMapper;
import com.campusbridge.community.mapper.PostInteractionMapper;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import com.campusbridge.community.service.impl.InteractionServiceImpl;
import com.campusbridge.support.ContentMySqlSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_MYSQL_TEST_URL", matches = ".+")
@Transactional
class PostPersistenceMySqlTest extends ContentMySqlSupport {
    @BeforeEach
    void createPost() {
        insertPost();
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
    void publicQueriesExcludePrivatePostStates() {
        jdbc.update("INSERT INTO posts(id,author_id,title,content,status) "
                + "VALUES(11,1,'Hidden','Body','HIDDEN'),"
                + "(12,1,'Pending','Body','PENDING_REVIEW')");
        PostMapper mapper = session.getMapper(PostMapper.class);
        var page = mapper.selectWithFilters(new Page<>(1, 20), null, null, null);
        assertThat(page.getRecords()).extracting(PostView.Row::id).containsExactly(10L);
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(mapper.selectWithFilters(new Page<>(1, 20), null, PostStatus.HIDDEN,
                null).getRecords()).isEmpty();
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

    @Test
    void replyPinningAndPostDeletionRespectActualForeignKeysAndEnums() {
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content) VALUES(20,10,2,'Reply')");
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

    @Test
    void postImageReferencesPersistInOrderAndRejectDuplicates() {
        jdbc.update("INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size,created_at) "
                + "VALUES(1,1,'POST','post/one.png','one.png','image/png',1,NOW()),"
                + "(2,1,'POST','post/two.png','two.png','image/png',1,NOW())");
        PostFileMapper mapper = session.getMapper(PostFileMapper.class);
        assertThat(mapper.insert(10L, 2L, 0)).isEqualTo(1);
        assertThat(mapper.insert(10L, 1L, 1)).isEqualTo(1);
        assertThat(mapper.selectFileIds(10L)).containsExactly(2L, 1L);
        assertThatThrownBy(() -> mapper.insert(10L, 1L, 2)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void authorViewAndEntityWritesUseIndependentModels() {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(1,'Student')");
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

    @Test
    void replyQueryMapsDisplayFieldsWithoutChangingEntities() {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(1,'Author'),(2,'Reader')");
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content,status) "
                + "VALUES(20,10,2,'Reply','PUBLISHED')");
        ReplyMapper replies = session.getMapper(ReplyMapper.class);
        assertThat(replies.selectRoots(new Page<>(1, 20, false), 10L, null).getRecords())
                .extracting(com.campusbridge.community.dto.view.ReplyView.Row::authorName)
                .containsExactly("Reader");
        assertThat(replies.selectById(20L).getAuthorId()).isEqualTo(2L);
    }
}
