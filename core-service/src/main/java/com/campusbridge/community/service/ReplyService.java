package com.campusbridge.community.service;

import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.dto.view.ReplyView;
import java.util.UUID;

public interface ReplyService {
    ReplyView createReply(UUID userId, UUID postId, CreateReplyRequest request);

    void deleteReply(UUID userId, UUID postId, UUID replyId);

    void hideReply(UUID postId, UUID replyId);
}
