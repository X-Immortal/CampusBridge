package com.campusbridge.core.task.dto.view;


public record TaskApplicationWithTask(
        TaskApplicationView application,
        TaskView task) {
}
