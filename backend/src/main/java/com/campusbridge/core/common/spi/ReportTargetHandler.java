package com.campusbridge.core.common.spi;

import java.util.List;
import java.util.Map;

public interface ReportTargetHandler {
    ReportTarget targetType();
    Evidence snapshot(long targetId, long reporterId);
    void punish(long targetId, long adminId, String reason);

    record Evidence(long ownerId, Map<String, Object> content, List<Long> fileIds) {
        public Evidence {
            content = Map.copyOf(content);
            fileIds = List.copyOf(fileIds);
        }
    }
}
