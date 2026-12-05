package com.campusbridge.core.notification.event;

import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.entity.Notification;
import com.campusbridge.core.notification.mapper.NotificationMapper;
import java.time.LocalDateTime;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@Slf4j
public class NotificationWriter {
    private final NotificationMapper mapper;
    private final ApplicationEventPublisher events;

    private final Executor writes;
    private final TransactionTemplate transactions;

    public NotificationWriter(NotificationMapper mapper, ApplicationEventPublisher events,
                              @Qualifier("notificationWrites") Executor writes,
                              PlatformTransactionManager manager) {
        this.mapper = mapper;
        this.events = events;
        this.writes = writes;
        this.transactions = new TransactionTemplate(manager);
        this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(NotificationRequested request) {
        try {
            writes.execute(() -> store(request));
        } catch (RejectedExecutionException ex) {
            log.warn("通知写入队列已满，未写入用户 {} 的 {} 通知", request.receiverId(), request.type(), ex);
        }
    }

    private void store(NotificationRequested request) {
        try {
            transactions.executeWithoutResult(status -> insert(request));
        } catch (DataAccessException | TransactionException ex) {
            log.error("未能写入用户 {} 的 {} 通知", request.receiverId(), request.type(), ex);
        }
    }

    private void insert(NotificationRequested request) {
        Notification row = new Notification();
        row.setReceiverId(request.receiverId());
        row.setType(request.type());
        row.setTitle(request.title());
        row.setContent(request.content());
        row.setRelatedType(request.relatedType());
        row.setRelatedId(request.relatedId());
        row.setCreatedAt(LocalDateTime.now());
        if (mapper.insert(row) != 1) {
            log.error("未能写入用户 {} 的 {} 通知", request.receiverId(), request.type());
            return;
        }
        events.publishEvent(new NotificationChanged(row.getReceiverId(), "notification.created",
                NotificationView.from(row)));
    }
}
