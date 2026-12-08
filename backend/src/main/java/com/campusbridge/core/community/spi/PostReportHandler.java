package com.campusbridge.core.community.spi;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.ContentReviewWithdrawn;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.common.spi.ReportTargetHandler;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.mapper.PostFileMapper;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.PostTagMapper;
import java.util.Map;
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
    public Evidence snapshot(long targetId, long reporterId) {
        var post = posts.lock(targetId);
        if (post == null || !post.getStatus().isPubliclyVisible()) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return new Evidence(post.getAuthorId(), Map.of("title", post.getTitle(), "content", post.getContent(),
                "tags", tags.selectByPostId(targetId), "status", post.getStatus()), images.selectFileIds(targetId));
    }

    @Override
    public void punish(long targetId, long adminId, String reason) {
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
