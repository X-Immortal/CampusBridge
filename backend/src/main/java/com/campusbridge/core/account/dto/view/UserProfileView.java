package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.credit.enums.CreditLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileView {
    private Long userId;
    private String nickname;
    private String bio;
    private String campus;
    private String college;
    private String avatarUrl;
    private String maskedStudentNumber;
    private List<String> interestTags;
    private List<String> skillTags;
    private Boolean verified;
    private CreditLevel creditLevel;
    private int creditScore;
}
