package com.campusbridge.account.dto.query;

import com.campusbridge.account.enums.VerificationStatus;
import com.campusbridge.common.page.PageQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VerificationQuery extends PageQuery {
    private VerificationStatus status;

    @Size(max = 200)
    private String keyword;
}
