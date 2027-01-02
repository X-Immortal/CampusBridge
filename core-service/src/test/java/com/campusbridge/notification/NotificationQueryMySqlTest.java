package com.campusbridge.notification;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.enums.NotificationCategory;
import com.campusbridge.notification.mapper.NotificationMapper;
import com.campusbridge.support.ContentMySqlSupport;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestIds.newId;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class NotificationQueryMySqlTest extends ContentMySqlSupport {
    @Test
    void notificationPageUsesTwoSelectsAndRespectsThreadVisibility() throws Exception {
        insertPost();
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES(?,?,'Author'),(?,?,'Reader')",
                newId(), uid(1), newId(), uid(2));
        jdbc.update("INSERT INTO replies(id,post_id,author_id,content,status) VALUES(?,?,?,'Original','PUBLISHED')",
                uid(20), uid(10), uid(1));
        for (int i = 1; i <= 25; i++) {
            jdbc.update("""
                    INSERT INTO replies(id,post_id,author_id,root_reply_id,parent_reply_id,content)
                    VALUES(?,?,?,?,?,'My comment')
                    """, uid(i + 20), uid(10), uid(2), uid(20), uid(20));
        }
        jdbc.update("""
                INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,reply_id)
                SELECT id,?,'POST_REPLY','New reply',content,'POST',post_id,author_id,id
                FROM replies WHERE author_id=?
                """, uid(1), uid(2));
        var mapper = session.getMapper(NotificationMapper.class);
        var query = new NotificationQuery();
        query.setCategory(NotificationCategory.SOCIAL);
        query.setKeyword("Reader");
        long before = selectCount();
        var page = mapper.listForReceiver(Page.of(1, 20), uid(1), query);
        assertThat(selectCount() - before).isEqualTo(2);
        assertThat(page.getTotal()).isEqualTo(25);
        assertThat(page.getRecords()).hasSize(20);
        var view = page.getRecords().get(0).toView(new ApiPaths("/api/v1"));
        assertThat(view.actor().nickname()).isEqualTo("Reader");
        assertThat(view.reply().parentContent()).isEqualTo("Original");
        assertThat(view.reply().canReply()).isTrue();
        jdbc.update("UPDATE posts SET comments_closed=TRUE WHERE id=?", uid(10));
        assertThat(mapper.findForReceiver(uid(1), view.id()).isCanReply()).isFalse();
        jdbc.update("UPDATE replies SET status='HIDDEN' WHERE id=?", uid(20));
        session.clearCache();
        var hidden = mapper.findForReceiver(uid(1), view.id()).toView(new ApiPaths("/api/v1"));
        assertThat(hidden.reply()).isNull();
        assertThat(hidden.content()).doesNotContain("My comment");
        query.setKeyword("My comment");
        assertThat(mapper.listForReceiver(Page.of(1, 20), uid(1), query).getTotal()).isZero();
    }

    private long selectCount() throws Exception {
        try (var statement = session.getConnection().createStatement();
             var result = statement.executeQuery("SHOW SESSION STATUS LIKE 'Com_select'")) {
            assertThat(result.next()).isTrue();
            return result.getLong(2);
        }
    }
}
