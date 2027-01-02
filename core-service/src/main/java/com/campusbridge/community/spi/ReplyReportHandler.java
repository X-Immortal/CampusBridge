package com.campusbridge.community.spi;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.common.spi.ReportTargetHandler;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.entity.Reply;
import com.campusbridge.community.enums.ReplyStatus;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import com.campusbridge.community.service.ReplyService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
    public Evidence snapshot(UUID targetId, UUID reporterId) {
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
    public void punish(UUID targetId, UUID adminId, String reason) {
        Reply reply = requireReply(targetId);
        replyService.hideReply(reply.getPostId(), targetId);
    }

    private Reply requireReply(UUID id) {
        Reply reply = replies.selectById(id);
        if (reply == null) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        return reply;
    }
}
