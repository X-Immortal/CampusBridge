package com.campusbridge.core.task.service;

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
public class TaskReputations {
    private final ReviewService reviews;

    public void attach(List<TaskView> tasks) {
        var users = new HashSet<Long>();
        for (TaskView task : tasks) {
            users.add(task.getRequesterId());
            if (task.getProviderId() != null) {
                users.add(task.getProviderId());
            }
        }
        var profiles = reviews.publicReputations(users);
        for (TaskView task : tasks) {
            task.setRequesterReputation(profiles.get(task.getRequesterId()));
            if (task.getProviderId() != null) {
                task.setProviderReputation(profiles.get(task.getProviderId()));
            }
        }
    }

    public void attachCandidates(List<TaskApplicationCandidateView> candidates) {
        var users = candidates.stream().map(TaskApplicationCandidateView::getApplicantId).collect(Collectors.toSet());
        var profiles = reviews.publicReputations(users);
        for (var candidate : candidates) {
            var profile = profiles.get(candidate.getApplicantId());
            candidate.setVerified(profile != null && profile.verified());
            if (profile != null) {
                candidate.setReviewSummary(profile.reviewSummary());
            }
        }
    }
}
