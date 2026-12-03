package com.campusbridge.core.community.service;

import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.Reply;

public interface ReplyNotificationService {
    void notifyReplyCreated(Post post, Reply reply, Reply parentReply);
}
