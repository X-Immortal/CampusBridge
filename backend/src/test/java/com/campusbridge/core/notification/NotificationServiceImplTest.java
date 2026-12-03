package com.campusbridge.core.notification;

import com.campusbridge.core.notification.entity.Notification;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.notification.enums.NotificationType;
import com.campusbridge.core.notification.mapper.NotificationMapper;
import com.campusbridge.core.notification.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceImplTest {
    @Test
    void notificationEventDeterminesPersistedRelatedType() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        when(mapper.insert(any(Notification.class))).thenReturn(1);
        var service = new NotificationServiceImpl(mapper);

        service.create(1L, NotificationType.POST_REPLY, "回复提醒", "正文", 10L);
        service.create(1L, NotificationType.TASK_COMPLETED, "任务完成", "正文", 20L);

        var records = ArgumentCaptor.forClass(Notification.class);
        verify(mapper, times(2)).insert(records.capture());
        assertThat(records.getAllValues()).extracting(Notification::getRelatedType)
                .containsExactly(ContentItemType.POST, ContentItemType.TASK);
        assertThat(records.getAllValues()).extracting(Notification::getRelatedId)
                .containsExactly(10L, 20L);
    }
}
