package com.campusbridge.core.notification.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.common.PageQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import java.util.Set;

@Getter
@Setter
@Schema(description = "通知筛选与分页参数")
public class NotificationQuery extends PageQuery {
    private boolean unreadOnly;
    private Set<NotificationType> types;
    @Size(max = 100)
    private String keyword;
}
