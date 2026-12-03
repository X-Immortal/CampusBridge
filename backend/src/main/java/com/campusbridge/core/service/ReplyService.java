package com.campusbridge.core.service;

import com.campusbridge.core.dto.request.CreateReplyRequest;
import com.campusbridge.core.dto.view.ReplyView;

public interface ReplyService {
    ReplyView createReply(Long userId, Long postId, CreateReplyRequest request);
}
