package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.enums.ApplicationStatus;
import lombok.AllArgsConstructor;
import com.campusbridge.core.review.dto.view.ReviewSummary;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskApplicationCandidateView {
    private Long applicationId;
    private Long applicantId;
    private String nickname;
    private String avatarUrl;
    private String bio;
    private String campus;
    private String college;
    private Boolean verified;
    private String creditLevel;
    private Integer creditScore;
    private ReviewSummary reviewSummary;
    private String message;
    private ApplicationStatus status;
    private LocalDateTime createdAt;
}
