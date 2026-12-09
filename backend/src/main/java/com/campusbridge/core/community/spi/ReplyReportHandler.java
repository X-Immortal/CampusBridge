package com.campusbridge.core.community.spi;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.common.spi.ReportTargetHandler;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import com.campusbridge.core.community.service.ReplyService;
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
    private final ReplyService replyService;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.REPLY;
    }

    @Override
    public Evidence snapshot(long targetId, long reporterId) {
        Reply initial = requireReply(targetId);
        Post post = posts.lock(initial.getPostId());
        Reply reply = replies.lock(targetId);
        if (post == null || !post.getStatus().isPubliclyVisible()
                || reply == null || reply.getStatus() != ReplyStatus.PUBLISHED
                || (reply.getRootReplyId() != null
                    && replies.lock(reply.getRootReplyId()).getStatus() != ReplyStatus.PUBLISHED)) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        return new Evidence(reply.getAuthorId(), Map.of("content", reply.getContent(), "postId", post.getId(),
                "postTitle", post.getTitle()), List.of());
    }

    @Override
    public void punish(long targetId, long adminId, String reason) {
        Reply reply = requireReply(targetId);
        replyService.hideReply(reply.getPostId(), targetId);
    }

    private Reply requireReply(long id) {
        Reply reply = replies.selectById(id);
        if (reply == null) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        return reply;
    }
}
