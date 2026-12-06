package com.campusbridge.core.task.dto.view;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

public record MyTaskApplicationView(
        TaskApplicationView application,
        @JsonIgnoreProperties("routeHint") TaskView task) {
}
