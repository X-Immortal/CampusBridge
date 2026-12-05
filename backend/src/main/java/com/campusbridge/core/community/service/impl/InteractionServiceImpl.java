package com.campusbridge.core.community.service.impl;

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
import com.campusbridge.core.community.dto.view.AcceptedReplyView;
import com.campusbridge.core.community.dto.view.PostInteractionView;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.enums.PostStatus;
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

import java.time.LocalDateTime;

@Transactional
@Service
@RequiredArgsConstructor
public class InteractionServiceImpl implements InteractionService {

    private final PostInteractionMapper interactionMapper;
    private final PostMapper postMapper;
    private final ReplyMapper replyMapper;
    private final ApplicationEventPublisher events;

    @Override
    public PostInteractionView createInteraction(
            Long userId, Long postId, CreatePostInteractionRequest request) {
        PostInteractionType type = request.getType();

        Post post = requirePostExists(postId);

        PostInteraction existing = interactionMapper.selectByUserTargetType(
                userId, InteractionTargetType.POST, postId, type);
        if (existing != null) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT,
                    "Already interacted with this post");
        }

        PostInteraction interaction = new PostInteraction();
        interaction.setUserId(userId);
        interaction.setTargetType(InteractionTargetType.POST);
        interaction.setTargetId(postId);
        interaction.setType(type);
        interaction.setCreatedAt(LocalDateTime.now());

        try {
            if (interactionMapper.insert(interaction) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to create interaction");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "Already interacted with this post");
        }

        updatePostCount(post, type, 1);
        return PostInteractionView.from(interaction);
    }

    @Override
    public void cancelInteraction(Long userId, Long postId, PostInteractionType type) {
        requirePostExists(postId);

        int deleted = interactionMapper.deleteByUserTargetType(
                userId, InteractionTargetType.POST, postId, type);
        if (deleted == 0) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "Interaction not found");
        }

        Post post = postMapper.selectById(postId);
        if (post != null) {
            updatePostCount(post, type, -1);
        }
    }

    @Override
    public AcceptedReplyView acceptReply(Long userId, Long postId, Long replyId) {
        Post post = requirePostExists(postId);
        if (!userId.equals(post.getAuthorId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        Reply reply = replyMapper.selectById(replyId);
        if (reply == null || reply.getStatus() != ReplyStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        if (!reply.getPostId().equals(postId)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "Reply does not belong to this post");
        }

        if (postMapper.updateAcceptedReply(postId, replyId) != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,
                    "Failed to accept reply");
        }

        if (!userId.equals(reply.getAuthorId()) && !replyId.equals(post.getAcceptedReplyId())) {
            events.publishEvent(new NotificationRequested(reply.getAuthorId(), "REPLY_ACCEPTED",
                    "回复已被采纳", post.getTitle(), RelatedType.POST, postId));
        }
        return new AcceptedReplyView(postId, replyId);
    }

    private Post requirePostExists(Long postId) {
        Post post = postMapper.lock(postId);
        if (post == null || (post.getStatus() != PostStatus.PUBLISHED && post.getStatus() != PostStatus.CLOSED)) {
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
    public List<PostView> getMarkedPosts(Long userId) {
        List<Long> postIds = interactionMapper.selectTargetIdsByUserAndType(
                userId, InteractionTargetType.POST, PostInteractionType.MARK);
        return postIds == null || postIds.isEmpty() ? List.of() : postMapper.selectPublishedByIds(postIds);
    }
}
