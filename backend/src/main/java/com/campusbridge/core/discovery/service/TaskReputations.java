package com.campusbridge.core.discovery.service;

import com.campusbridge.core.discovery.dto.view.TaskCandidateView;
import com.campusbridge.core.discovery.dto.view.TaskListItemView;
import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.task.dto.view.TaskView;
import java.util.List;

public interface TaskReputations {
    List<TaskListItemView> attach(List<TaskView> tasks);

    List<TaskCandidateView> attachCandidates(List<TaskApplicationCandidateView> candidates);
}
