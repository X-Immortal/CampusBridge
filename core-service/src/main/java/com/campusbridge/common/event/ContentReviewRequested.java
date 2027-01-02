package com.campusbridge.common.event;

import com.campusbridge.common.spi.ContentTarget;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ContentReviewRequested(ContentTarget targetType, UUID targetId, UUID authorId,
                                     Map<String, Object> textSnapshot, List<UUID> fileIds, String hitReason) {
    public ContentReviewRequested {
        textSnapshot = Map.copyOf(textSnapshot);
        fileIds = List.copyOf(fileIds);
    }
}
