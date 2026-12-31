package com.campusbridge.task.dto.view;

import org.jspecify.annotations.Nullable;

public record TaskApplicationWithTask(
        TaskApplicationView application,
        @Nullable TaskView task) {
}
