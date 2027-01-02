package com.campusbridge.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.entity.Notification;
import com.campusbridge.common.enums.NotificationType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {
    Page<NotificationRow> listForReceiver(Page<NotificationRow> page, UUID userId, NotificationQuery query);

    NotificationRow findForReceiver(UUID userId, UUID notificationId);

    record UnreadTotal(NotificationType type, long total) {
    }

    @Select("SELECT type, COUNT(*) total FROM notifications WHERE receiver_id=#{userId} AND read_at IS NULL "
            + "GROUP BY type")
    List<UnreadTotal> unreadTotals(UUID userId);

    default int deleteForReceiver(UUID userId, UUID notificationId) {
        return delete(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getReceiverId, userId).eq(Notification::getId, notificationId));
    }

    default int markRead(UUID userId, UUID notificationId, LocalDateTime now) {
        return update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getReceiverId, userId).eq(Notification::getId, notificationId)
                .isNull(Notification::getReadAt).set(Notification::getReadAt, now));
    }

    @Select("SELECT id FROM notifications WHERE receiver_id=#{userId} AND read_at IS NULL ORDER BY id FOR UPDATE")
    List<UUID> lockUnreadIds(UUID userId);

    default int markBatchRead(UUID userId, List<UUID> ids, LocalDateTime now) {
        return update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getReceiverId, userId).in(Notification::getId, ids)
                .isNull(Notification::getReadAt).set(Notification::getReadAt, now));
    }
}
