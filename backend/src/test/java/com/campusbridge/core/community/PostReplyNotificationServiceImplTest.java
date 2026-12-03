package com.campusbridge.core.community;

import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.notification.enums.NotificationType;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import com.campusbridge.core.notification.service.NotificationService;
import com.campusbridge.core.community.service.impl.ReplyNotificationServiceImpl;
import com.campusbridge.core.community.service.impl.ReplyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PostReplyNotificationServiceImplTest {
    private final PostMapper posts = mock(PostMapper.class);
    private final ReplyMapper replies = mock(ReplyMapper.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final ReplyServiceImpl service = new ReplyServiceImpl(replies, posts,
            new ReplyNotificationServiceImpl(notifications));

    @BeforeEach
    void setUp() {
        Post post = new Post();
        post.setId(7L);
        post.setAuthorId(10L);
        post.setTitle("Campus post");
        post.setStatus(PostStatus.PUBLISHED);
        when(posts.selectById(7L)).thenReturn(post);
        when(posts.incrementReplyCount(7L)).thenReturn(1);
        when(replies.insert(any(Reply.class))).thenReturn(1);
    }

    @Test
    void topLevelReplyNotifiesPostAuthorAndLinksPost() {
        service.createReply(30L, 7L, request(null));
        verify(notifications).create(eq(10L), eq(NotificationType.POST_REPLY),
                eq("帖子收到新回复"), contains("A new reply"), eq(7L));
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
        verify(notifications).create(eq(40L), eq(NotificationType.POST_REPLY),
                eq("你的回复收到新回复"), anyString(), eq(7L));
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
