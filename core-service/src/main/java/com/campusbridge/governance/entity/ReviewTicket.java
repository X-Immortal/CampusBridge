package com.campusbridge.governance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import java.util.List;
import java.util.Map;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.governance.enums.TicketStatus;

@Data
@TableName(value = "content_review_tickets", autoResultMap = true)
public class ReviewTicket {
    @TableId(type = IdType.INPUT) private UUID id;
    private ContentTarget targetType;
    private UUID targetId;
    private UUID authorId;
    @TableField(typeHandler = JacksonTypeHandler.class) private Map<String, Object> textSnapshot;
    @TableField(typeHandler = JacksonTypeHandler.class) private List<UUID> fileIds;
    private String hitReason;
    private TicketStatus status;
    private UUID handlerId;
    private String decisionNote;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
