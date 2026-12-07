package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.task.entity.FulfillmentHistory;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FulfillmentHistoryMapper extends BaseMapper<FulfillmentHistory> {
    default List<FulfillmentHistory> selectForFulfillment(long fulfillmentId) {
        return selectList(Wrappers.<FulfillmentHistory>lambdaQuery()
                .eq(FulfillmentHistory::getFulfillmentId, fulfillmentId)
                .orderByAsc(FulfillmentHistory::getCreatedAt, FulfillmentHistory::getId));
    }
}
