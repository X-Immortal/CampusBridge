package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.task.service.TaskReputations;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.task.dto.view.TaskView;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskReputationsImpl implements TaskReputations {
    private final ReviewService reviews;

    @Override
    public List<TaskView> attach(List<TaskView> tasks) {
        if (tasks.isEmpty()) {
            return tasks;
        }
        var users = new HashSet<Long>();
        for (TaskView task : tasks) {
            users.add(task.requesterId());
            if (task.providerId() != null) {
                users.add(task.providerId());
            }
        }
        var profiles = reviews.publicReputations(users);
        return tasks.stream().map(task -> task.withReputations(profiles.get(task.requesterId()),
                task.providerId() == null ? null : profiles.get(task.providerId()))).toList();
    }

    @Override
    public List<TaskApplicationCandidateView> attachCandidates(List<TaskApplicationCandidateView> candidates) {
        if (candidates.isEmpty()) {
            return candidates;
        }
        var users = candidates.stream().map(TaskApplicationCandidateView::applicantId).collect(Collectors.toSet());
        var profiles = reviews.publicReputations(users);
        return candidates.stream().map(candidate -> {
            var profile = profiles.get(candidate.applicantId());
            return candidate.withReputation(profile != null && profile.verified(),
                    profile == null ? null : profile.reviewSummary());
        }).toList();
    }
}
