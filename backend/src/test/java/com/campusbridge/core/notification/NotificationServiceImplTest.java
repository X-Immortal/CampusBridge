package com.campusbridge.core.notification;

import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.notification.enums.NotificationType;
import com.campusbridge.core.notification.mapper.NotificationMapper;
import com.campusbridge.core.notification.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class NotificationServiceImplTest {
    @Test
    void businessWritesPublishRequestInTheCurrentTransaction() {
        var mapper = mock(NotificationMapper.class);
        var events = mock(ApplicationEventPublisher.class);
        var service = new NotificationServiceImpl(mapper, events);
        service.create(1L, NotificationType.POST_REPLY, "收到回复", "正文", 10L);
        verify(events).publishEvent(new NotificationRequested(1L, "POST_REPLY", "收到回复", "正文", RelatedType.POST, 10L));
        verifyNoInteractions(mapper);
    }
}
