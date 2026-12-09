package com.campusbridge.core.account.dto.query;

import com.campusbridge.core.common.PageQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserSearchQuery extends PageQuery {
    @Size(max = 200)
    private String keyword;
}
