package com.campusbridge.core.chat.spi;

import com.campusbridge.core.chat.entity.Message;
import com.campusbridge.core.chat.enums.MessageType;
import com.campusbridge.core.chat.mapper.MessageMapper;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.common.spi.ReportTargetHandler;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MessageReportHandler implements ReportTargetHandler {
    private final MessageMapper messages;

    @Override
    public ReportTarget targetType() {
        return ReportTarget.MESSAGE;
    }

    @Override
    public Evidence snapshot(long targetId, long reporterId) {
        Message target = messages.selectOwnedById(targetId, reporterId);
        if (target == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        long conversationId = target.getConversationId();
        List<Message> window = new ArrayList<>(messages.before(conversationId, targetId, 4));
        Collections.reverse(window);
        window.add(target);
        window.addAll(messages.after(conversationId, targetId, 4));
        var fileIds = window.stream().map(Message::getFileId).filter(Objects::nonNull).distinct().toList();
        List<MessageEvidence> snapshot = window.stream().map(MessageEvidence::from).toList();
        return new Evidence(target.getSenderId(),
                Map.of("conversationId", conversationId, "targetMessageId", targetId, "messages", snapshot,
                        "targetContent", Objects.requireNonNullElse(target.getContent(), "")), fileIds);
    }

    private record MessageEvidence(long id, long senderId, MessageType type, String content, Long fileId,
                                   ContentItemType contextType, Long contextId, LocalDateTime createdAt) {
        private static MessageEvidence from(Message message) {
            return new MessageEvidence(message.getId(), message.getSenderId(), message.getType(), message.getContent(),
                    message.getFileId(), message.getContextType(), message.getContextId(), message.getCreatedAt());
        }
    }

    @Override
    public void punish(long targetId, long adminId, String reason) {
        // 举报裁决保留原消息，治理模块负责信用与账号处分。
    }
}
