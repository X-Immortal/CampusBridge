package com.campusbridge.task.dto.view;


public record TaskApplicationWithTask(
        TaskApplicationView application,
        TaskView task) {
}
