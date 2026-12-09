package com.campusbridge.core.community.service;

import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.dto.view.ReplyView;

public interface ReplyService {
    ReplyView createReply(Long userId, Long postId, CreateReplyRequest request);

    void deleteReply(long userId, long postId, long replyId);

    void hideReply(long postId, long replyId);
}
