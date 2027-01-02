package com.campusbridge.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.payment.entity.PointTransaction;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PointTransactionMapper extends BaseMapper<PointTransaction> {
    default boolean hasVerificationAward(UUID userId) {
        return exists(Wrappers.<PointTransaction>lambdaQuery().eq(PointTransaction::getUserId, userId)
                .eq(PointTransaction::getType, PointTransaction.Type.INITIAL_VERIFICATION));
    }

    default Page<PointTransaction> transactions(Page<PointTransaction> page, UUID userId, UUID before) {
        return selectPage(page, Wrappers.<PointTransaction>lambdaQuery().eq(PointTransaction::getUserId, userId)
                .apply(before != null, "(created_at, id) < (SELECT created_at, id FROM point_transactions"
                        + " WHERE user_id = {0} AND id = {1})", userId, before)
                .orderByDesc(PointTransaction::getCreatedAt, PointTransaction::getId));
    }
}
