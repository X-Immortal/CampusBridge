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
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestIds.newId;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@Transactional
class PostPersistenceMySqlTest extends ContentMySqlSupport {
    @BeforeEach
    void createPost() {
        insertPost();
    }

    @Test
    void postTagConstraintsEnforceDistinctTagsAndFiveSlots() {
        String insert = "INSERT INTO post_tags(post_id,tag,slot) VALUES(?,?,?)";
        jdbc.update(insert, uid(10), "学习", 0);
        assertThatThrownBy(() -> jdbc.update(insert, uid(10), "学习", 1))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(insert, uid(10), "活动", 0))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(insert, uid(10), "活动", 5))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_post_tags_slot");
        assertThatThrownBy(() -> jdbc.update(insert, uid(10), "", 1))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_post_tags_text");
    }

    @Test
    void publicQueriesExcludePrivatePostStates() {
        jdbc.update("""
                INSERT INTO posts(id,author_id,title,content,status)
                VALUES(?,?,'Hidden','Body','HIDDEN'),(?,?,'Pending','Body','PENDING_REVIEW')
                """, uid(11), uid(1), uid(12), uid(1));
        PostMapper mapper = session.getMapper(PostMapper.class);
        var page = mapper.selectWithFilters(new Page<>(1, 20), null, null, null);
        assertThat(page.getRecords()).extracting(PostView.Row::id).containsExactly(uid(10));
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(mapper.selectWithFilters(new Page<>(1, 20), null, PostStatus.HIDDEN,
                null).getRecords()).isEmpty();
    }

    @Test
    void postAndReplyFiltersKeepPageTotalsConsistent() {
        jdbc.update("""
                INSERT INTO posts(id,author_id,title,content,status)
                VALUES(?,?,'Parcel question','Body','PUBLISHED'),
                       (?,?,'Parcel delivery','Body','PUBLISHED'),
                       (?,?,'Parcel pending','Body','PENDING_REVIEW'),
                       (?,?,'Other question','Body','PUBLISHED')
                """, uid(11), uid(1), uid(12), uid(1), uid(13), uid(1), uid(14), uid(1));
        jdbc.update("INSERT INTO post_tags(post_id,tag,slot) VALUES (?,'快递',0),(?,'校园',1),(?,'快递',0),(?,'快递',0)",
                uid(11), uid(11), uid(12), uid(13));
        jdbc.update("""
                INSERT INTO replies(id,post_id,author_id,content,created_at)
                VALUES(?,?,?,'First reply','2026-01-01 10:00:00'),
                       (?,?,?,'Second reply','2026-01-01 11:00:00'),
                       (?,?,?,'Latest reply','2026-01-01 12:00:00'),
                       (?,?,?,'Pending reply','2026-01-01 13:00:00')
                """,
                newId(), uid(11), uid(2), newId(), uid(11), uid(2), newId(), uid(12), uid(2), newId(), uid(13), uid(2));
        PostMapper mapper = session.getMapper(PostMapper.class);
        var posts = mapper.selectWithFilters(new Page<>(2, 1), "快递",
                PostStatus.PUBLISHED, "Parcel");
        assertThat(posts.getRecords()).hasSize(1);
        assertThat(posts.getTotal()).isEqualTo(2);
        var replied = mapper.selectRepliedByUser(new Page<>(1, 20), uid(2), "快递",
                PostStatus.PUBLISHED, "Parcel");
        assertThat(replied.getRecords()).extracting(PostView.Row::id).containsExactly(uid(12), uid(11));
        assertThat(replied.getTotal()).isEqualTo(2);
        assertThat(replied.getRecords().get(1).tags()).containsExactlyInAnyOrder("快递", "校园");
        var missing = mapper.selectRepliedByUser(new Page<>(1, 20), uid(2), "快递",
                PostStatus.PUBLISHED, "missing");
        assertThat(missing.getRecords()).isEmpty();
        assertThat(missing.getTotal()).isZero();
        var beyondLastPage = mapper.selectRepliedByUser(
                new Page<>(3, 1), uid(2), "快递", PostStatus.PUBLISHED, "Parcel");
        assertThat(beyondLastPage.getRecords()).isEmpty();
        assertThat(beyondLastPage.getTotal()).isEqualTo(2);
        assertThat(beyondLastPage.getCurrent()).isEqualTo(3);
    }

    @Test
    void replyPinningAndPostDeletionRespectActualForeignKeysAndEnums() {
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content) VALUES(?,?,?,'Reply')",
                uid(20), uid(10), uid(2));
        PostMapper posts = session.getMapper(PostMapper.class);
        InteractionServiceImpl service = new InteractionServiceImpl(
                session.getMapper(PostInteractionMapper.class), posts, session.getMapper(ReplyMapper.class),
                mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
        service.pinReply(uid(1), uid(10), uid(20));
        assertThat(jdbc.queryForObject("SELECT pinned_reply_id FROM posts WHERE id=?", UUID.class, uid(10)))
                .isEqualTo(uid(20));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM post_interactions", Integer.class)).isZero();
        assertThat(posts.markDeletedById(uid(10))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM replies WHERE post_id=?", Integer.class, uid(10)))
                .isEqualTo(1);
        assertThat(posts.selectWithFilters(new Page<>(1, 20), null, null, null).getRecords()).isEmpty();
    }

    @Test
    void postImageReferencesPersistInOrderAndRejectDuplicates() {
        jdbc.update("""
                INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size,created_at)
                VALUES(?,?,'POST','post/one.png','one.png','image/png',1,NOW()),
                       (?,?,'POST','post/two.png','two.png','image/png',1,NOW())
                """, uid(1), uid(1), uid(2), uid(1));
        PostFileMapper mapper = session.getMapper(PostFileMapper.class);
        assertThat(mapper.insert(uid(10), uid(2), 0)).isEqualTo(1);
        assertThat(mapper.insert(uid(10), uid(1), 1)).isEqualTo(1);
        assertThat(mapper.selectFileIds(uid(10))).containsExactly(uid(2), uid(1));
        assertThatThrownBy(() -> mapper.insert(uid(10), uid(1), 2)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void authorViewAndEntityWritesUseIndependentModels() {
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES(?,?,'Student')", newId(), uid(1));
        PostMapper posts = session.getMapper(PostMapper.class);
        var view = posts.selectDetailById(uid(10));
        assertThat(view.authorName()).isEqualTo("Student");
        Post post = posts.selectById(uid(10));
        assertThat(post.getTitle()).isEqualTo("Original");
        post.setId(null);
        post.setTitle("Another post");
        assertThat(view.title()).isEqualTo("Original");
        assertThat(posts.insert(post)).isEqualTo(1);
        assertThat(post.getId().version()).isEqualTo(7);
        post.setTitle("Updated title");
        assertThat(posts.updateById(post)).isEqualTo(1);
        assertThat(posts.selectDetailById(post.getId()).authorName()).isEqualTo("Student");
        assertThat(posts.selectDetailById(post.getId()).title()).isEqualTo("Updated title");
    }

    @Test
    void locatesNestedReplyAcrossBothPagesAndExcludesInvisibleRows() {
        for (int i = 1; i <= 22; i++) {
            jdbc.update("INSERT INTO replies(id,post_id,author_id,content) VALUES(?,?,?,'Root')",
                uid(i), uid(10), uid(1));
            jdbc.update("""
                    INSERT INTO replies(id,post_id,author_id,root_reply_id,parent_reply_id,content)
                    VALUES(?,?,?,?,?, 'Child')
                    """, uid(i + 22), uid(10), uid(2), uid(i), uid(i));
        }
        for (int i = 45; i <= 65; i++) {
            jdbc.update("""
                    INSERT INTO replies(id,post_id,author_id,root_reply_id,parent_reply_id,content)
                    VALUES(?,?,?,?,?,'More')
                    """, uid(i), uid(10), uid(1), uid(22), uid(44));
        }
        jdbc.update("UPDATE replies SET status='DELETED' WHERE id IN (?,?)", uid(3), uid(45));
        var replies = session.getMapper(ReplyMapper.class);
        var location = replies.locate(uid(10), uid(65));
        assertThat(location.rootId()).isEqualTo(uid(22));
        assertThat(location.rootOffset()).isEqualTo(20);
        assertThat(location.childOffset()).isEqualTo(20);
        assertThat(replies.locate(uid(10), uid(22)).childOffset()).isNull();
        assertThat(replies.locate(uid(10), uid(25))).isNull();
        assertThat(replies.locate(uid(11), uid(65))).isNull();
        jdbc.update("UPDATE posts SET status='HIDDEN' WHERE id=?", uid(10));
        session.clearCache();
        assertThat(replies.locate(uid(10), uid(65))).isNull();
    }

    @Test
    void replyQueryMapsDisplayFieldsWithoutChangingEntities() {
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES(?,?,'Author'),(?,?,'Reader')",
                newId(), uid(1), newId(), uid(2));
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content,status) VALUES(?,?,?,'Reply','PUBLISHED')",
                uid(20), uid(10), uid(2));
        ReplyMapper replies = session.getMapper(ReplyMapper.class);
        assertThat(replies.selectRoots(new Page<>(1, 20, false), uid(10), null).getRecords())
                .extracting(com.campusbridge.community.dto.view.ReplyView.Row::authorName)
                .containsExactly("Reader");
        assertThat(replies.selectById(uid(20)).getAuthorId()).isEqualTo(uid(2));
    }
}
