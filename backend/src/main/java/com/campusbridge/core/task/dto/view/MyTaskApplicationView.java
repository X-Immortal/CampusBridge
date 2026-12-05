package com.campusbridge.core.task.dto.view;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MyTaskApplicationView {
    private TaskApplicationView application;
    private TaskView task;
}
