package com.campusbridge.core.community.service.impl;

import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.community.service.ReplyNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ReplyNotificationServiceImpl implements ReplyNotificationService {
    private final ApplicationEventPublisher events;

    @Override
    public void notifyReplyCreated(Post post, Reply reply, Reply parentReply) {
        Long receiverId = parentReply == null ? post.getAuthorId() : parentReply.getAuthorId();
        if (reply.getAuthorId().equals(receiverId)) {
            return;
        }

        String title = parentReply == null ? "帖子收到新回复" : "你的回复收到新回复";
        String content = "帖子“" + post.getTitle() + "”：" + reply.getContent();
        events.publishEvent(new NotificationRequested(receiverId, "POST_REPLY", title, content,
                RelatedType.POST, post.getId()));
    }
}
