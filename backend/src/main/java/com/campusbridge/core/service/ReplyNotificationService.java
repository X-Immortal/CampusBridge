package com.campusbridge.core.service;

import com.campusbridge.core.entity.Post;
import com.campusbridge.core.entity.Reply;

public interface ReplyNotificationService {
    void notifyReplyCreated(Post post, Reply reply, Reply parentReply);
}
