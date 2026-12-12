package com.campusbridge.notification.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.notification.enums.NotificationCategory;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import java.util.Set;

@Getter
@Setter
@Schema(description = "通知筛选与分页参数")
public class NotificationQuery extends PageQuery {
    private boolean unreadOnly;
    private NotificationCategory category;
    private Set<NotificationType> types;
    @Size(max = 100)
    private String keyword;
}
