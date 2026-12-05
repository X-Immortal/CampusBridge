package com.campusbridge.core.community.service.impl;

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
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Transactional
@Service
@RequiredArgsConstructor
public class ReplyServiceImpl implements ReplyService {
    private final ReplyMapper replyMapper;
    private final PostMapper postMapper;
    private final ApplicationEventPublisher events;
    private final ContentChecker checker;

    @Override
    public ReplyView createReply(Long userId, Long postId, CreateReplyRequest request) {
        var check = checker.check(ContentChecker.Mode.IMMEDIATE, request.getContent());
        if (check.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_BLOCKED, check.reason());
        }
        Post post = postMapper.lock(postId);
        if (post == null || post.getStatus() != PostStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }

        Reply parentReply = null;
        if (request.getParentReplyId() != null) {
            parentReply = replyMapper.selectById(request.getParentReplyId());
            if (parentReply == null || !postId.equals(parentReply.getPostId())
                    || parentReply.getStatus() != ReplyStatus.PUBLISHED) {
                throw new BusinessException(
                        ErrorCode.INVALID_REQUEST,
                        "parent reply does not belong to this post");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        Reply reply = new Reply();
        reply.setPostId(postId);
        reply.setAuthorId(userId);
        reply.setParentReplyId(request.getParentReplyId());
        reply.setContent(request.getContent());
        reply.setStatus(ReplyStatus.PUBLISHED);
        reply.setLikeCount(0);
        reply.setCreatedAt(now);

        // Lock the parent before the child insert acquires its foreign-key shared lock.
        if (postMapper.incrementReplyCount(postId) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "Post no longer accepts replies");
        }

        if (replyMapper.insert(reply) != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,
                    "Failed to create reply");
        }

        notifyReplyCreated(post, reply, parentReply);

        return ReplyView.from(reply);
    }

    private void notifyReplyCreated(Post post, Reply reply, Reply parentReply) {
        Long receiverId = parentReply == null ? post.getAuthorId() : parentReply.getAuthorId();
        if (reply.getAuthorId().equals(receiverId)) {
            return;
        }

        String title = parentReply == null ? "帖子收到新回复" : "你的回复收到新回复";
        String content = "帖子“" + post.getTitle() + "”：" + reply.getContent();
        events.publishEvent(new NotificationRequested(receiverId, "POST_REPLY", title, content,
                RelatedType.POST, post.getId()));
    }
}
