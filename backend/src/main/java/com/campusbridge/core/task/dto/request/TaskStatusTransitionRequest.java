package com.campusbridge.core.task.dto.request;

import com.campusbridge.core.task.enums.TaskStatusTransitionAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskStatusTransitionRequest {
    @NotNull(message = "action is required")
    public TaskStatusTransitionAction action;

    @Size(max = 300, message = "reason is too long")
    public String reason;
}
