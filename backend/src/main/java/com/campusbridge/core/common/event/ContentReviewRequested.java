package com.campusbridge.core.common.event;

import com.campusbridge.core.common.spi.ContentTarget;
import java.util.List;
import java.util.Map;

public record ContentReviewRequested(ContentTarget targetType, long targetId, long authorId,
                                     Map<String, Object> textSnapshot, List<Long> fileIds, String hitReason) {
    public ContentReviewRequested {
        textSnapshot = Map.copyOf(textSnapshot);
        fileIds = List.copyOf(fileIds);
    }
}
