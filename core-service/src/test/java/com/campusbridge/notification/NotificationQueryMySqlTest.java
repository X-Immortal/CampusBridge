package com.campusbridge.notification;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.enums.NotificationCategory;
import com.campusbridge.notification.mapper.NotificationMapper;
import com.campusbridge.support.ContentMySqlSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_MYSQL_TEST_URL", matches = ".+")
@Transactional
class NotificationQueryMySqlTest extends ContentMySqlSupport {
    @Test
    void notificationPageUsesTwoSelectsAndRespectsThreadVisibility() throws Exception {
        insertPost();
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
        var mapper = session.getMapper(NotificationMapper.class);
        var query = new NotificationQuery();
        query.setCategory(NotificationCategory.SOCIAL);
        query.setKeyword("Reader");
        long before = selectCount();
        var page = mapper.listForReceiver(Page.of(1, 20), 1L, query);
        assertThat(selectCount() - before).isEqualTo(2);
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

    private long selectCount() throws Exception {
        try (var statement = session.getConnection().createStatement();
             var result = statement.executeQuery("SHOW SESSION STATUS LIKE 'Com_select'")) {
            assertThat(result.next()).isTrue();
            return result.getLong(2);
        }
    }
}
