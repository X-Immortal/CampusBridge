package com.campusbridge.core.payment.dto.query;

import com.campusbridge.core.common.PageQuery;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PointTransactionQuery extends PageQuery {
    @Positive
    private Long before;
}
