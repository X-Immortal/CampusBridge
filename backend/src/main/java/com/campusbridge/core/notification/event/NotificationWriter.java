package com.campusbridge.core.notification.event;

import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.entity.Notification;
import com.campusbridge.core.notification.mapper.NotificationMapper;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class NotificationWriter {
    private final NotificationMapper mapper;
    private final ApplicationEventPublisher events;

    @Async("notificationWrites")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void store(NotificationRequested request) {
        Notification row = new Notification();
        row.setReceiverId(request.receiverId());
        row.setType(request.type());
        row.setTitle(request.title());
        row.setContent(request.content());
        row.setRelatedType(request.relatedType());
        row.setRelatedId(request.relatedId());
        row.setCreatedAt(LocalDateTime.now());
        if (mapper.insert(row) != 1) {
            throw new IllegalStateException("通知入库失败");
        }
        events.publishEvent(new NotificationChanged(row.getReceiverId(), "notification.created",
                NotificationView.from(row)));
    }
}
