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
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.enums.ReportState;

@Data
@TableName(value = "reports", autoResultMap = true)
public class ContentReport {
    @TableId(type = IdType.INPUT) private UUID id;
    private UUID reporterId;
    private ReportTarget targetType;
    private UUID targetId;
    private UUID targetOwnerId;
    private String reason;
    private String description;
    @TableField(typeHandler = JacksonTypeHandler.class) private Map<String, Object> evidenceSnapshot;
    @TableField(typeHandler = JacksonTypeHandler.class) private List<UUID> evidenceFileIds;
    private ReportState status;
    private UUID moderationDecisionId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
