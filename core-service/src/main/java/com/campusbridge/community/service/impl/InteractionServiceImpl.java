package com.campusbridge.community.service.impl;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.community.dto.view.PostView;
import java.util.List;
import com.campusbridge.community.enums.InteractionTargetType;
import com.campusbridge.community.enums.ReplyStatus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.community.dto.request.CreatePostInteractionRequest;
import com.campusbridge.community.dto.view.PinnedReplyView;
import com.campusbridge.community.dto.view.PostInteractionView;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.entity.PostInteraction;
import com.campusbridge.community.entity.Reply;
import com.campusbridge.community.enums.PostInteractionType;
import com.campusbridge.community.mapper.PostInteractionMapper;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import com.campusbridge.community.service.InteractionService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@Service
@RequiredArgsConstructor
public class InteractionServiceImpl implements InteractionService {

    private final PostInteractionMapper interactionMapper;
    private final PostMapper postMapper;
    private final ReplyMapper replyMapper;
    private final ApplicationEventPublisher events;
    private final ApiPaths apiPaths;

    @Override
    public PostInteractionView createInteraction(
            UUID userId, UUID postId, CreatePostInteractionRequest request) {
        PostInteractionType type = request.type();

        Post post = requirePostExists(postId);

        var interaction = insertInteraction(userId, InteractionTargetType.POST, postId, type);
        updatePostCount(post, type, 1);
        return interaction;
    }

    @Override
    public void cancelInteraction(UUID userId, UUID postId, PostInteractionType type) {
        Post post = requirePostExists(postId);
        deleteInteraction(userId, InteractionTargetType.POST, postId, type);
        updatePostCount(post, type, -1);
    }

    @Override
    public PinnedReplyView pinReply(UUID userId, UUID postId, UUID replyId) {
        Post post = requireOwnPost(userId, postId);
        Reply reply = requirePublishedReply(postId, replyId);
        if (reply.getRootReplyId() != null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "仅可置顶一级回复");
        }

        if (!replyId.equals(post.getPinnedReplyId())) {
            writePin(postId, replyId);
            if (!userId.equals(reply.getAuthorId())) {
                events.publishEvent(new NotificationRequested(reply.getAuthorId(), NotificationType.REPLY_PINNED,
                        "回复已被置顶", post.getTitle(), RelatedType.POST, postId, userId, replyId));
            }
        }
        return new PinnedReplyView(postId, replyId);
    }

    @Override
    public void unpinReply(UUID userId, UUID postId) {
        Post post = requireOwnPost(userId, postId);
        if (post.getPinnedReplyId() != null) {
            writePin(postId, null);
        }
    }

    @Override
    public PostInteractionView likeReply(UUID userId, UUID postId, UUID replyId) {
        requirePostExists(postId);
        requirePublishedReply(postId, replyId);
        var interaction = insertInteraction(userId, InteractionTargetType.REPLY, replyId, PostInteractionType.LIKE);
        updateReplyLikeCount(replyId, 1);
        return interaction;
    }

    @Override
    public void unlikeReply(UUID userId, UUID postId, UUID replyId) {
        requirePostExists(postId);
        requirePublishedReply(postId, replyId);
        deleteInteraction(userId, InteractionTargetType.REPLY, replyId, PostInteractionType.LIKE);
        updateReplyLikeCount(replyId, -1);
    }

    private PostInteractionView insertInteraction(UUID userId, InteractionTargetType targetType, UUID targetId,
                                                  PostInteractionType type) {
        PostInteraction interaction = new PostInteraction();
        interaction.setUserId(userId);
        interaction.setTargetType(targetType);
        interaction.setTargetId(targetId);
        interaction.setType(type);
        try {
            if (interactionMapper.insert(interaction) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "操作失败");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "已经执行过该操作");
        }
        return PostInteractionView.from(interaction);
    }

    private void deleteInteraction(UUID userId, InteractionTargetType targetType, UUID targetId,
                                   PostInteractionType type) {
        if (interactionMapper.deleteByUserTargetType(userId, targetType, targetId, type) != 1) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "互动记录不存在");
        }
    }

    private void updateReplyLikeCount(UUID replyId, int delta) {
        if (replyMapper.adjustLikeCount(replyId, delta) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }

    private Reply requirePublishedReply(UUID postId, UUID replyId) {
        Reply reply = replyMapper.lock(replyId);
        if (reply == null || !postId.equals(reply.getPostId()) || reply.getStatus() != ReplyStatus.PUBLISHED
                || (reply.getRootReplyId() != null
                    && replyMapper.lock(reply.getRootReplyId()).getStatus() != ReplyStatus.PUBLISHED)) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        return reply;
    }

    private Post requireOwnPost(UUID userId, UUID postId) {
        Post post = requirePostExists(postId);
        if (!userId.equals(post.getAuthorId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return post;
    }

    private void writePin(UUID postId, UUID replyId) {
        if (postMapper.updatePinnedReply(postId, replyId) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }

    private Post requirePostExists(UUID postId) {
        Post post = postMapper.lock(postId);
        if (post == null || !post.getStatus().isPubliclyVisible()) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return post;
    }

    private void updatePostCount(Post post, PostInteractionType type, int delta) {
        if (postMapper.adjustInteractionCount(post.getId(), type, delta) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "帖子当前不可操作");
        }
    }
    @Override
    public List<PostView> getMarkedPosts(UUID userId, String tag) {
        return postMapper.selectMarkedByUser(userId, tag == null || tag.isBlank() ? null : tag.strip()).stream()
                .map(row -> row.toView(apiPaths)).toList();
    }
}
