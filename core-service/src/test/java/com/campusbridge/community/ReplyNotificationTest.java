package com.campusbridge.community;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.community.enums.ReplyStatus;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.entity.Reply;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.community.service.impl.ReplyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ReplyNotificationTest {
    private final PostMapper posts = mock(PostMapper.class);
    private final ReplyMapper replies = mock(ReplyMapper.class);
    private final ApplicationEventPublisher notifications = mock(ApplicationEventPublisher.class);
    private final ReplyServiceImpl service = new ReplyServiceImpl(replies, posts,
            notifications, new ContentChecker(), new ApiPaths("/api/v1"));

    @BeforeEach
    void setUp() {
        Post post = new Post();
        post.setId(7L);
        post.setAuthorId(10L);
        post.setTitle("Campus post");
        post.setStatus(PostStatus.PUBLISHED);
        when(posts.lock(7L)).thenReturn(post);
        when(posts.incrementReplyCount(7L)).thenReturn(1);
        when(replies.insert(any(Reply.class))).thenAnswer(invocation -> {
            invocation.<Reply>getArgument(0).setId(20L);
            return 1;
        });
    }

    @Test
    void topLevelReplyNotifiesPostAuthorAndLinksPost() {
        service.createReply(30L, 7L, request(null));
        verify(notifications).publishEvent(new NotificationRequested(10, NotificationType.POST_REPLY, "帖子收到新回复",
                "帖子“Campus post”：A new reply", RelatedType.POST, 7L, 30L, 20L));
    }

    @Test
    void nestedReplyNotifiesParentReplyAuthor() {
        Reply parent = new Reply();
        parent.setId(19L);
        parent.setPostId(7L);
        parent.setAuthorId(40L);
        parent.setStatus(ReplyStatus.PUBLISHED);
        when(replies.lock(19L)).thenReturn(parent);
        service.createReply(30L, 7L, request(19L));
        verify(notifications).publishEvent(new NotificationRequested(40, NotificationType.POST_REPLY, "你的回复收到新回复",
                "帖子“Campus post”：A new reply", RelatedType.POST, 7L, 30L, 20L));
    }

    @Test
    void selfReplyDoesNotCreateNotification() {
        service.createReply(10L, 7L, request(null));
        verifyNoInteractions(notifications);
    }

    private CreateReplyRequest request(Long parentId) {
        return new CreateReplyRequest(parentId, "A new reply");
    }
}
