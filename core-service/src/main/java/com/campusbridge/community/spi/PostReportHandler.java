package com.campusbridge.community.spi;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.common.spi.ReportTargetHandler;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.mapper.PostFileMapper;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.PostTagMapper;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
@RequiredArgsConstructor
public class PostReportHandler implements ReportTargetHandler {
    private final PostMapper posts;
    private final PostTagMapper tags;
    private final PostFileMapper images;
    private final ApplicationEventPublisher events;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.POST;
    }

    @Override
    public Evidence snapshot(UUID targetId, UUID reporterId) {
        var post = posts.lock(targetId);
        if (post == null || !post.getStatus().isPubliclyVisible()) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return new Evidence(post.getAuthorId(), Map.of("title", post.getTitle(), "content", post.getContent(),
                "tags", tags.selectByPostId(targetId), "status", post.isCommentsClosed() ? PostStatus.CLOSED
                        : post.getStatus()), images.selectFileIds(targetId));
    }

    @Override
    public void punish(UUID targetId, UUID adminId, String reason) {
        var post = posts.lock(targetId);
        if (post == null) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        if (post.getStatus() == PostStatus.HIDDEN || post.getStatus() == PostStatus.DELETED) {
            return;
        }
        if (posts.transition(targetId, post.getStatus(), PostStatus.HIDDEN) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        if (post.getStatus() == PostStatus.PENDING_REVIEW) {
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.POST, targetId, post.getAuthorId()));
        }
    }
}
