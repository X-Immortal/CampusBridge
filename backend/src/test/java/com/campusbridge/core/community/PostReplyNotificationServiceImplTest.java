package com.campusbridge.core.community;

import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.community.service.impl.ReplyNotificationServiceImpl;
import com.campusbridge.core.community.service.impl.ReplyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PostReplyNotificationServiceImplTest {
    private final PostMapper posts = mock(PostMapper.class);
    private final ReplyMapper replies = mock(ReplyMapper.class);
    private final ApplicationEventPublisher notifications = mock(ApplicationEventPublisher.class);
    private final ReplyServiceImpl service = new ReplyServiceImpl(replies, posts,
            new ReplyNotificationServiceImpl(notifications), new ContentChecker());

    @BeforeEach
    void setUp() {
        Post post = new Post();
        post.setId(7L);
        post.setAuthorId(10L);
        post.setTitle("Campus post");
        post.setStatus(PostStatus.PUBLISHED);
        when(posts.lock(7L)).thenReturn(post);
        when(posts.incrementReplyCount(7L)).thenReturn(1);
        when(replies.insert(any(Reply.class))).thenReturn(1);
    }

    @Test
    void topLevelReplyNotifiesPostAuthorAndLinksPost() {
        service.createReply(30L, 7L, request(null));
        verify(notifications).publishEvent(new NotificationRequested(10, "POST_REPLY", "帖子收到新回复",
                "帖子“Campus post”：A new reply", RelatedType.POST, 7L));
    }

    @Test
    void nestedReplyNotifiesParentReplyAuthor() {
        Reply parent = new Reply();
        parent.setId(19L);
        parent.setPostId(7L);
        parent.setAuthorId(40L);
        parent.setStatus(ReplyStatus.PUBLISHED);
        when(replies.selectById(19L)).thenReturn(parent);
        service.createReply(30L, 7L, request(19L));
        verify(notifications).publishEvent(new NotificationRequested(40, "POST_REPLY", "你的回复收到新回复",
                "帖子“Campus post”：A new reply", RelatedType.POST, 7L));
    }

    @Test
    void selfReplyDoesNotCreateNotification() {
        service.createReply(10L, 7L, request(null));
        verifyNoInteractions(notifications);
    }

    private CreateReplyRequest request(Long parentId) {
        CreateReplyRequest request = new CreateReplyRequest();
        request.setContent("A new reply");
        request.setParentReplyId(parentId);
        return request;
    }
}
