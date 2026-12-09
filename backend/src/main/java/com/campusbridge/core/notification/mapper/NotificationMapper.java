package com.campusbridge.core.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.notification.dto.query.NotificationQuery;
import com.campusbridge.core.notification.entity.Notification;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {
    default Page<Notification> listForReceiver(long userId, NotificationQuery query) {
        var filters = Wrappers.<Notification>lambdaQuery().eq(Notification::getReceiverId, userId)
                .isNull(query.isUnreadOnly(), Notification::getReadAt)
                .in(query.getTypes() != null && !query.getTypes().isEmpty(), Notification::getType, query.getTypes());
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            String keyword = query.getKeyword().trim();
            filters.and(group -> group.like(Notification::getTitle, keyword)
                    .or().like(Notification::getContent, keyword));
        }
        return selectPage(new Page<>(query.getPage(), query.getSize()),
                filters.orderByDesc(Notification::getCreatedAt, Notification::getId));
    }

    default long countUnread(long userId) {
        return selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getReceiverId, userId).isNull(Notification::getReadAt));
    }

    default Notification findForReceiver(long userId, long notificationId) {
        return selectOne(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getReceiverId, userId).eq(Notification::getId, notificationId));
    }

    default int deleteForReceiver(long userId, long notificationId) {
        return delete(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getReceiverId, userId).eq(Notification::getId, notificationId));
    }

    default int markRead(long userId, long notificationId, LocalDateTime now) {
        return update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getReceiverId, userId).eq(Notification::getId, notificationId)
                .isNull(Notification::getReadAt).set(Notification::getReadAt, now));
    }

    default int markAllRead(long userId, LocalDateTime now) {
        return update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getReceiverId, userId).isNull(Notification::getReadAt)
                .set(Notification::getReadAt, now));
    }
}
