package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.review.dto.view.ReviewSummary;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserHomepageView {
    private Long userId;
    private String nickname;
    private String avatarUrl;
    private String bio;
    private String campus;
    private String college;
    private Boolean verified;
    private CreditLevel creditLevel;
    private int creditScore;
    private List<String> interestTags;
    private List<String> skillTags;
    private ReviewSummary reviewSummary;
}
