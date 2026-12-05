package com.campusbridge.core.notification.service.impl;

import com.campusbridge.core.notification.enums.NotificationStreamEvent;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.entity.Notification;
import com.campusbridge.core.notification.event.NotificationChanged;
import com.campusbridge.core.notification.mapper.NotificationMapper;
import com.campusbridge.core.notification.service.NotificationWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationWriterImpl implements NotificationWriter {
    private final NotificationMapper mapper;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(NotificationRequested request) {
        Notification row = new Notification();
        row.setReceiverId(request.receiverId());
        row.setType(request.type());
        row.setTitle(request.title());
        row.setContent(request.content());
        row.setRelatedType(request.relatedType());
        row.setRelatedId(request.relatedId());
        if (mapper.insert(row) != 1) {
            log.error("未能写入用户 {} 的 {} 通知", request.receiverId(), request.type());
            return;
        }
        events.publishEvent(new NotificationChanged(row.getReceiverId(), NotificationStreamEvent.CREATED,
                NotificationView.from(row)));
    }
}
