package com.campusbridge.discovery.dto.view;

import org.jspecify.annotations.Nullable;

public record ContentTitleView(Kind type, long id, String title, @Nullable Long postId) {
    public enum Kind { TASK, POST, USER, REPLY }
}
