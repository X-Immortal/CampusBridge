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
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.enums.ReportState;

@Data
@TableName(value = "reports", autoResultMap = true)
public class ContentReport {
    @TableId(type = IdType.AUTO) private Long id;
    private Long reporterId;
    private ReportTarget targetType;
    private Long targetId;
    private Long targetOwnerId;
    private String reason;
    private String description;
    @TableField(typeHandler = JacksonTypeHandler.class) private Map<String, Object> evidenceSnapshot;
    @TableField(typeHandler = JacksonTypeHandler.class) private List<Long> evidenceFileIds;
    private ReportState status;
    private Long moderationDecisionId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
