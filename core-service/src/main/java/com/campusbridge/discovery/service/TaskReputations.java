package com.campusbridge.discovery.service;

import com.campusbridge.discovery.dto.view.TaskCandidateView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.task.dto.view.TaskView;
import java.util.List;

public interface TaskReputations {
    List<TaskListItemView> attach(List<TaskView> tasks);

    List<TaskCandidateView> attachCandidates(List<TaskApplicationCandidateView> candidates);
}
