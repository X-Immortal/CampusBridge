package com.campusbridge.account.dto.query;

import com.campusbridge.common.page.PageQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminUserQuery extends PageQuery {
    @Size(max = 200)
    private String keyword;
    private Boolean enabled;
    private Boolean verified;
}
