package com.campusbridge.community.service;

import com.campusbridge.community.dto.view.PostView;
import java.util.List;

import com.campusbridge.community.dto.request.CreatePostInteractionRequest;
import com.campusbridge.community.dto.view.PinnedReplyView;
import com.campusbridge.community.dto.view.PostInteractionView;
import com.campusbridge.community.enums.PostInteractionType;

public interface InteractionService {
    PostInteractionView createInteraction(Long userId, Long postId, CreatePostInteractionRequest request);

    void cancelInteraction(Long userId, Long postId, PostInteractionType type);

    PinnedReplyView pinReply(Long userId, Long postId, Long replyId);
    void unpinReply(Long userId, Long postId);

    PostInteractionView likeReply(Long userId, Long postId, Long replyId);

    void unlikeReply(Long userId, Long postId, Long replyId);

    List<PostView> getMarkedPosts(Long userId, String tag);
}
