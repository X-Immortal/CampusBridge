package com.campusbridge.community.spi;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.ContentReviewHandler;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.mapper.PostMapper;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
@RequiredArgsConstructor
public class PostReviewHandler implements ContentReviewHandler {
    private final PostMapper posts;

    @Override
    public ContentTarget targetType() {
        return ContentTarget.POST;
    }

    @Override
    public void lockForDecision(UUID targetId, Map<String, Object> snapshot) {
        var post = posts.lock(targetId);
        if (post == null || post.getStatus() != PostStatus.PENDING_REVIEW) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "帖子已不在待审状态");
        }
    }

    @Override
    public void approve(UUID targetId, UUID adminId) {
        decide(targetId, PostStatus.PUBLISHED);
    }

    @Override
    public void reject(UUID targetId, UUID adminId, String reason) {
        decide(targetId, PostStatus.REJECTED);
    }

    private void decide(UUID targetId, PostStatus next) {
        if (posts.transition(targetId, PostStatus.PENDING_REVIEW, next) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "帖子已不在待审状态");
        }
    }
}
