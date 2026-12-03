package com.campusbridge.core.service;

import com.campusbridge.core.dto.request.CreatePostInteractionRequest;
import com.campusbridge.core.dto.view.AcceptedReplyView;
import com.campusbridge.core.entity.PostInteraction;
import com.campusbridge.core.enums.PostInteractionType;

public interface InteractionService {
    PostInteraction createInteraction(Long userId, Long postId, CreatePostInteractionRequest request);

    void cancelInteraction(Long userId, Long postId, PostInteractionType type);

    AcceptedReplyView acceptReply(Long userId, Long postId, Long replyId);
}
