package com.campusbridge.common.spi;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ReportTargetHandler {
    ReportTarget targetType();
    Evidence snapshot(UUID targetId, UUID reporterId);
    void punish(UUID targetId, UUID adminId, String reason);

    record Evidence(UUID ownerId, Map<String, Object> content, List<UUID> fileIds) {
        public Evidence {
            content = Map.copyOf(content);
            fileIds = List.copyOf(fileIds);
        }
    }
}
