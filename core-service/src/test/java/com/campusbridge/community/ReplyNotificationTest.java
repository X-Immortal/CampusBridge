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
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.community.service.impl.ReplyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.campusbridge.support.TestIds.uid;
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
        post.setId(uid(7));
        post.setAuthorId(uid(10));
        post.setTitle("Campus post");
        post.setStatus(PostStatus.PUBLISHED);
        when(posts.lock(uid(7))).thenReturn(post);
        when(posts.incrementReplyCount(uid(7))).thenReturn(1);
        when(replies.insert(any(Reply.class))).thenAnswer(invocation -> {
            invocation.<Reply>getArgument(0).setId(uid(20));
            return 1;
        });
    }

    @Test
    void topLevelReplyNotifiesPostAuthorAndLinksPost() {
        service.createReply(uid(30), uid(7), request(null));
        verify(notifications).publishEvent(new NotificationRequested(uid(10), NotificationType.POST_REPLY, "帖子收到新回复",
                "帖子“Campus post”：A new reply", RelatedType.POST, uid(7), uid(30), uid(20)));
    }

    @Test
    void nestedReplyNotifiesParentReplyAuthor() {
        Reply parent = new Reply();
        parent.setId(uid(19));
        parent.setPostId(uid(7));
        parent.setAuthorId(uid(40));
        parent.setStatus(ReplyStatus.PUBLISHED);
        when(replies.lock(uid(19))).thenReturn(parent);
        service.createReply(uid(30), uid(7), request(uid(19)));
        verify(notifications).publishEvent(new NotificationRequested(uid(40), NotificationType.POST_REPLY, "你的回复收到新回复",
                "帖子“Campus post”：A new reply", RelatedType.POST, uid(7), uid(30), uid(20)));
    }

    @Test
    void selfReplyDoesNotCreateNotification() {
        service.createReply(uid(10), uid(7), request(null));
        verifyNoInteractions(notifications);
    }

    private CreateReplyRequest request(UUID parentId) {
        return new CreateReplyRequest(parentId, "A new reply");
    }
}
