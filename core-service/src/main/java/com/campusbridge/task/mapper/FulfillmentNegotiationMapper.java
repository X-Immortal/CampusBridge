package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.task.entity.FulfillmentNegotiation;
import com.campusbridge.task.enums.NegotiationStatus;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FulfillmentNegotiationMapper extends BaseMapper<FulfillmentNegotiation> {
    @Select("SELECT * FROM fulfillment_negotiations WHERE pending_fulfillment_id=#{id} FOR UPDATE")
    FulfillmentNegotiation lockPending(long id);

    @Select("SELECT * FROM fulfillment_negotiations WHERE fulfillment_id=#{id} ORDER BY id DESC")
    List<FulfillmentNegotiation> listForFulfillment(long id);

    default int resolve(FulfillmentNegotiation row) {
        return update(row, Wrappers.<FulfillmentNegotiation>lambdaUpdate()
                .eq(FulfillmentNegotiation::getId, row.getId())
                .eq(FulfillmentNegotiation::getStatus, NegotiationStatus.PENDING));
    }
}
