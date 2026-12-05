package com.campusbridge.core.community.spi;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.ContentReviewHandler;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.mapper.PostMapper;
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
    public void approve(long targetId, long adminId) {
        decide(targetId, PostStatus.PUBLISHED);
    }

    @Override
    public void reject(long targetId, long adminId, String reason) {
        decide(targetId, PostStatus.REJECTED);
    }

    private void decide(long targetId, PostStatus next) {
        if (posts.transition(targetId, PostStatus.PENDING_REVIEW, next) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "帖子已不在待审状态");
        }
    }
}
