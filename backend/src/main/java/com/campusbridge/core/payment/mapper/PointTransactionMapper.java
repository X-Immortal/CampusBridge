package com.campusbridge.core.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.payment.entity.PointTransaction;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PointTransactionMapper extends BaseMapper<PointTransaction> {
    default boolean hasVerificationAward(long userId) {
        return exists(Wrappers.<PointTransaction>lambdaQuery().eq(PointTransaction::getUserId, userId)
                .eq(PointTransaction::getType, PointTransaction.Type.INITIAL_VERIFICATION));
    }

    default Page<PointTransaction> transactions(Page<PointTransaction> page, long userId, Long before) {
        return selectPage(page, Wrappers.<PointTransaction>lambdaQuery().eq(PointTransaction::getUserId, userId)
                .lt(before != null, PointTransaction::getId, before).orderByDesc(PointTransaction::getId));
    }
}
