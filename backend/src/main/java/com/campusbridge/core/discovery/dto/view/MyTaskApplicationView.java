package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.review.dto.view.PublicReputation;
import com.campusbridge.core.task.dto.view.TaskApplicationView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record MyTaskApplicationView(TaskApplicationView application, AppliedTaskView task) {
    public record AppliedTaskView(@JsonUnwrapped @JsonIgnoreProperties("routeHint") TaskView summary,
                                  PublicReputation requesterReputation, PublicReputation providerReputation) {
        public AppliedTaskView(TaskListItemView item) {
            this(item.task(), item.requesterReputation(), item.providerReputation());
        }
    }
}
