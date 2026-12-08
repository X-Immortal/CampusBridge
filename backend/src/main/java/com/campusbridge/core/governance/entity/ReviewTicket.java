package com.campusbridge.core.governance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import java.util.List;
import java.util.Map;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.governance.enums.TicketStatus;

@Data
@TableName(value = "content_review_tickets", autoResultMap = true)
public class ReviewTicket {
    @TableId(type = IdType.AUTO) private Long id;
    private ContentTarget targetType;
    private Long targetId;
    private Long authorId;
    @TableField(typeHandler = JacksonTypeHandler.class) private Map<String, Object> textSnapshot;
    @TableField(typeHandler = JacksonTypeHandler.class) private List<Long> fileIds;
    private String hitReason;
    private TicketStatus status;
    private Long handlerId;
    private String decisionNote;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
