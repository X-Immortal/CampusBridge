package com.campusbridge.discovery.dto.view;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ContentTitleView(Kind type, UUID id, String title, @Nullable UUID postId) {
    public enum Kind { TASK, POST, USER, REPLY }
}
