package com.campusbridge.core.community.service.impl;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.dto.view.ReplyView;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import com.campusbridge.core.community.service.ReplyService;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Transactional
@Service
@RequiredArgsConstructor
public class ReplyServiceImpl implements ReplyService {
    private final ReplyMapper replyMapper;
    private final PostMapper postMapper;
    private final ApplicationEventPublisher events;
    private final ContentChecker checker;
    private final ApiPaths apiPaths;

    @Override
    public ReplyView createReply(Long userId, Long postId, CreateReplyRequest request) {
        var check = checker.check(ContentChecker.Mode.IMMEDIATE, request.content());
        if (check.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_BLOCKED, check.reason());
        }
        Post post = postMapper.lock(postId);
        if (post == null || post.getStatus() != PostStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }

        Reply parentReply = null;
        Long rootReplyId = null;
        if (request.parentReplyId() != null) {
            parentReply = replyMapper.lock(request.parentReplyId());
            if (parentReply == null || !postId.equals(parentReply.getPostId())
                    || parentReply.getStatus() != ReplyStatus.PUBLISHED || !hasPublishedRoot(parentReply)) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "被回复的内容不可见");
            }
            rootReplyId = parentReply.getRootReplyId() == null ? parentReply.getId() : parentReply.getRootReplyId();
        }

        Reply reply = new Reply();
        reply.setPostId(postId);
        reply.setAuthorId(userId);
        reply.setRootReplyId(rootReplyId);
        reply.setParentReplyId(request.parentReplyId());
        reply.setContent(request.content());
        reply.setStatus(ReplyStatus.PUBLISHED);
        reply.setLikeCount(0);

        if (postMapper.incrementReplyCount(postId) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "Post no longer accepts replies");
        }

        if (replyMapper.insert(reply) != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,
                    "Failed to create reply");
        }

        notifyReplyCreated(post, reply, parentReply);

        var row = replyMapper.selectReply(postId, reply.getId(), userId);
        return row == null ? null : row.toView(apiPaths);
    }

    @Override
    public void deleteReply(long userId, long postId, long replyId) {
        Reply reply = lockForRemoval(postId, replyId, true);
        if (!Objects.equals(reply.getAuthorId(), userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (reply.getStatus() != ReplyStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        remove(reply, ReplyStatus.DELETED);
    }

    @Override
    public void hideReply(long postId, long replyId) {
        Reply reply = lockForRemoval(postId, replyId, false);
        if (reply.getStatus() == ReplyStatus.PUBLISHED) {
            remove(reply, ReplyStatus.HIDDEN);
        }
    }

    private Reply lockForRemoval(long postId, long replyId, boolean publicPostOnly) {
        Post post = postMapper.lock(postId);
        if (post == null || (publicPostOnly && !post.getStatus().isPubliclyVisible())) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        Reply reply = replyMapper.lock(replyId);
        if (reply == null || reply.getPostId() != postId) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        return reply;
    }

    private void remove(Reply reply, ReplyStatus next) {
        if (replyMapper.remove(reply.getId(), next) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        if (!hasPublishedRoot(reply)) {
            return;
        }

        long visibleCount = 1;
        if (reply.getRootReplyId() == null) {
            visibleCount += replyMapper.countPublishedChildren(reply.getPostId(), reply.getId());
        }
        if (postMapper.removeVisibleReplies(reply.getPostId(), reply.getId(), visibleCount) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }

    private boolean hasPublishedRoot(Reply reply) {
        if (reply.getRootReplyId() == null) {
            return true;
        }
        Reply root = replyMapper.lock(reply.getRootReplyId());
        return root != null && root.getStatus() == ReplyStatus.PUBLISHED;
    }

    private void notifyReplyCreated(Post post, Reply reply, Reply parentReply) {
        Long receiverId = parentReply == null ? post.getAuthorId() : parentReply.getAuthorId();
        if (reply.getAuthorId().equals(receiverId)) {
            return;
        }

        String title = parentReply == null ? "帖子收到新回复" : "你的回复收到新回复";
        String content = "帖子“" + post.getTitle() + "”：" + reply.getContent();
        events.publishEvent(new NotificationRequested(receiverId, NotificationType.POST_REPLY, title, content,
                RelatedType.POST, post.getId()));
    }
}
