package com.campusbridge.core.notification.event;

import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.notification.service.NotificationWriter;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
public class NotificationEventListener {
    private final NotificationWriter writer;
    private final Executor writes;

    public NotificationEventListener(NotificationWriter writer, @Qualifier("notificationWrites") Executor writes) {
        this.writer = writer;
        this.writes = writes;
    }

    @TransactionalEventListener
    public void afterCommit(NotificationRequested request) {
        try {
            writes.execute(() -> store(request));
        } catch (RejectedExecutionException ex) {
            log.warn("通知写入队列已满，未写入用户 {} 的 {} 通知", request.receiverId(), request.type(), ex);
        }
    }

    private void store(NotificationRequested request) {
        try {
            writer.write(request);
        } catch (DataAccessException | TransactionException ex) {
            log.error("未能写入用户 {} 的 {} 通知", request.receiverId(), request.type(), ex);
        }
    }
}
