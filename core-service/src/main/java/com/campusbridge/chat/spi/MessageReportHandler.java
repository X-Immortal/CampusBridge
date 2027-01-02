package com.campusbridge.chat.spi;

import com.campusbridge.chat.entity.Message;
import com.campusbridge.chat.enums.MessageType;
import com.campusbridge.chat.mapper.MessageMapper;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.chat.enums.MessageContextType;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.common.spi.ReportTargetHandler;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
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
    public Evidence snapshot(UUID targetId, UUID reporterId) {
        Message target = messages.selectOwnedById(targetId, reporterId);
        if (target == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        UUID conversationId = target.getConversationId();
        List<Message> window = new ArrayList<>(messages.before(conversationId, target.getMessageSequence(), 4));
        Collections.reverse(window);
        window.add(target);
        window.addAll(messages.after(conversationId, target.getMessageSequence(), 4));
        var fileIds = window.stream().map(Message::getFileId).filter(Objects::nonNull).distinct().toList();
        List<MessageEvidence> snapshot = window.stream().map(MessageEvidence::from).toList();
        return new Evidence(target.getSenderId(),
                Map.of("conversationId", conversationId, "targetMessageId", targetId, "messages", snapshot,
                        "targetContent", Objects.requireNonNullElse(target.getContent(), "")), fileIds);
    }

    private record MessageEvidence(UUID id, UUID senderId, MessageType type, String content, UUID fileId,
                                   MessageContextType contextType, UUID contextId, LocalDateTime createdAt) {
        private static MessageEvidence from(Message message) {
            return new MessageEvidence(message.getId(), message.getSenderId(), message.getType(), message.getContent(),
                    message.getFileId(), message.getContextType(), message.getContextId(), message.getCreatedAt());
        }
    }

    @Override
    public void punish(UUID targetId, UUID adminId, String reason) {
        // 举报裁决保留原消息，治理模块负责账号处分。
    }
}
