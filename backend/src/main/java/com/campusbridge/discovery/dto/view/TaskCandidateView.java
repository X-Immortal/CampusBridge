package com.campusbridge.discovery.dto.view;

import com.campusbridge.review.dto.view.ReviewSummary;
import com.campusbridge.task.dto.view.TaskApplicationCandidateView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record TaskCandidateView(@JsonUnwrapped TaskApplicationCandidateView application, boolean verified,
                                ReviewSummary reviewSummary) {
}
