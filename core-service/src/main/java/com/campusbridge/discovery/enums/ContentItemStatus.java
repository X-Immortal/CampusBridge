package com.campusbridge.discovery.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "公开内容流中的帖子与任务状态")
public enum ContentItemStatus {
    PUBLISHED, OPEN
}
