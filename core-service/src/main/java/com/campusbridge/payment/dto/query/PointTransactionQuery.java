package com.campusbridge.payment.dto.query;

import com.campusbridge.common.page.PageQuery;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PointTransactionQuery extends PageQuery {
    @Positive
    private Long before;
}
