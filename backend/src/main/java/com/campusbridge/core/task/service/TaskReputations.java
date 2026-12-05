package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.task.dto.view.TaskView;
import java.util.List;

public interface TaskReputations {
    List<TaskView> attach(List<TaskView> tasks);

    List<TaskApplicationCandidateView> attachCandidates(List<TaskApplicationCandidateView> candidates);
}
