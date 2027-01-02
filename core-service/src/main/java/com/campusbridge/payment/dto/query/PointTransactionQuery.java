package com.campusbridge.payment.dto.query;

import com.campusbridge.common.page.PageQuery;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PointTransactionQuery extends PageQuery {
    private UUID before;
}
