package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.review.dto.view.ReviewSummary;
import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record TaskCandidateView(@JsonUnwrapped TaskApplicationCandidateView application, boolean verified,
                                ReviewSummary reviewSummary) {
}
