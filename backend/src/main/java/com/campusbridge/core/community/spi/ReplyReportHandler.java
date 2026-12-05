package com.campusbridge.core.community.spi;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.common.spi.ReportTargetHandler;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
@RequiredArgsConstructor
public class ReplyReportHandler implements ReportTargetHandler {
    private final PostMapper posts;
    private final ReplyMapper replies;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.REPLY;
    }

    @Override
    public Evidence snapshot(long targetId, long reporterId) {
        Reply initial = requireReply(targetId);
        Post post = posts.lock(initial.getPostId());
        Reply reply = requireReply(targetId);
        if (post == null || (post.getStatus() != PostStatus.PUBLISHED && post.getStatus() != PostStatus.CLOSED)
                || reply.getStatus() != ReplyStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.POST_003_REPLY_NOT_FOUND);
        }
        return new Evidence(reply.getAuthorId(), Map.of("content", reply.getContent(), "postId", post.getId(),
                "postTitle", post.getTitle()), List.of());
    }

    @Override
    public void punish(long targetId, long adminId, String reason) {
        Reply reply = requireReply(targetId);
        posts.lock(reply.getPostId());
        if (replies.hide(targetId) == 1 && posts.hideReply(reply.getPostId(), targetId) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
    }

    private Reply requireReply(long id) {
        Reply reply = replies.selectById(id);
        if (reply == null) {
            throw new BusinessException(ErrorCode.POST_003_REPLY_NOT_FOUND);
        }
        return reply;
    }
}
