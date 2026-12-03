package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.entity.TaskApplication;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MyTaskApplicationView {
    private TaskApplication application;
    private TaskView task;
}
