package com.campusbridge.core.community.service.impl;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.community.dto.view.PostView;
import java.util.List;

import com.campusbridge.core.community.enums.InteractionTargetType;
import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.community.dto.request.CreatePostInteractionRequest;
import com.campusbridge.core.community.dto.view.PinnedReplyView;
import com.campusbridge.core.community.dto.view.PostInteractionView;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.PostInteraction;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.PostInteractionType;
import com.campusbridge.core.community.mapper.PostInteractionMapper;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import com.campusbridge.core.community.service.InteractionService;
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
            Long userId, Long postId, CreatePostInteractionRequest request) {
        PostInteractionType type = request.type();

        Post post = requirePostExists(postId);

        var interaction = insertInteraction(userId, InteractionTargetType.POST, postId, type);
        updatePostCount(post, type, 1);
        return interaction;
    }

    @Override
    public void cancelInteraction(Long userId, Long postId, PostInteractionType type) {
        Post post = requirePostExists(postId);
        deleteInteraction(userId, InteractionTargetType.POST, postId, type);
        updatePostCount(post, type, -1);
    }

    @Override
    public PinnedReplyView pinReply(Long userId, Long postId, Long replyId) {
        Post post = requireOwnPost(userId, postId);
        Reply reply = requirePublishedReply(postId, replyId);
        if (reply.getRootReplyId() != null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "仅可置顶一级回复");
        }

        if (!replyId.equals(post.getPinnedReplyId())) {
            writePin(postId, replyId);
            if (!userId.equals(reply.getAuthorId())) {
                events.publishEvent(new NotificationRequested(reply.getAuthorId(), NotificationType.REPLY_PINNED,
                        "回复已被置顶", post.getTitle(), RelatedType.POST, postId));
            }
        }
        return new PinnedReplyView(postId, replyId);
    }

    @Override
    public void unpinReply(Long userId, Long postId) {
        Post post = requireOwnPost(userId, postId);
        if (post.getPinnedReplyId() != null) {
            writePin(postId, null);
        }
    }

    @Override
    public PostInteractionView likeReply(Long userId, Long postId, Long replyId) {
        requirePostExists(postId);
        requirePublishedReply(postId, replyId);
        var interaction = insertInteraction(userId, InteractionTargetType.REPLY, replyId, PostInteractionType.LIKE);
        updateReplyLikeCount(replyId, 1);
        return interaction;
    }

    @Override
    public void unlikeReply(Long userId, Long postId, Long replyId) {
        requirePostExists(postId);
        requirePublishedReply(postId, replyId);
        deleteInteraction(userId, InteractionTargetType.REPLY, replyId, PostInteractionType.LIKE);
        updateReplyLikeCount(replyId, -1);
    }

    private PostInteractionView insertInteraction(long userId, InteractionTargetType targetType, long targetId,
                                                  PostInteractionType type) {
        PostInteraction interaction = new PostInteraction();
        interaction.setUserId(userId);
        interaction.setTargetType(targetType);
        interaction.setTargetId(targetId);
        interaction.setType(type);
        try {
            if (interactionMapper.insert(interaction) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to create interaction");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "已经执行过该操作");
        }
        return PostInteractionView.from(interaction);
    }

    private void deleteInteraction(long userId, InteractionTargetType targetType, long targetId,
                                   PostInteractionType type) {
        if (interactionMapper.deleteByUserTargetType(userId, targetType, targetId, type) != 1) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "互动记录不存在");
        }
    }

    private void updateReplyLikeCount(long replyId, int delta) {
        if (replyMapper.adjustLikeCount(replyId, delta) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }

    private Reply requirePublishedReply(Long postId, long replyId) {
        Reply reply = replyMapper.lock(replyId);
        if (reply == null || !postId.equals(reply.getPostId()) || reply.getStatus() != ReplyStatus.PUBLISHED
                || (reply.getRootReplyId() != null
                    && replyMapper.lock(reply.getRootReplyId()).getStatus() != ReplyStatus.PUBLISHED)) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        return reply;
    }

    private Post requireOwnPost(Long userId, Long postId) {
        Post post = requirePostExists(postId);
        if (!userId.equals(post.getAuthorId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return post;
    }

    private void writePin(Long postId, Long replyId) {
        if (postMapper.updatePinnedReply(postId, replyId) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }

    private Post requirePostExists(Long postId) {
        Post post = postMapper.lock(postId);
        if (post == null || !post.getStatus().isPubliclyVisible()) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return post;
    }

    private void updatePostCount(Post post, PostInteractionType type, int delta) {
        if (postMapper.adjustInteractionCount(post.getId(), type, delta) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "Post is no longer available");
        }
    }
    @Override
    public List<PostView> getMarkedPosts(Long userId, String tag) {
        return postMapper.selectMarkedByUser(userId, tag == null || tag.isBlank() ? null : tag.strip()).stream()
                .map(row -> row.toView(apiPaths)).toList();
    }
}
