package com.campusbridge.community.service;

import com.campusbridge.community.dto.view.PostView;
import java.util.List;
import com.campusbridge.community.dto.request.CreatePostInteractionRequest;
import com.campusbridge.community.dto.view.PinnedReplyView;
import com.campusbridge.community.dto.view.PostInteractionView;
import com.campusbridge.community.enums.PostInteractionType;
import java.util.UUID;

public interface InteractionService {
    PostInteractionView createInteraction(UUID userId, UUID postId, CreatePostInteractionRequest request);

    void cancelInteraction(UUID userId, UUID postId, PostInteractionType type);

    PinnedReplyView pinReply(UUID userId, UUID postId, UUID replyId);
    void unpinReply(UUID userId, UUID postId);

    PostInteractionView likeReply(UUID userId, UUID postId, UUID replyId);

    void unlikeReply(UUID userId, UUID postId, UUID replyId);

    List<PostView> getMarkedPosts(UUID userId, String tag);
}
