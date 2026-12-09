package com.campusbridge.core.credit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.credit.entity.UserCredit;
import com.campusbridge.core.credit.enums.CreditLevel;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserCreditMapper extends BaseMapper<UserCredit> {
    default UserCredit findByUser(long userId) {
        return selectOne(Wrappers.<UserCredit>lambdaQuery().eq(UserCredit::getUserId, userId));
    }

    default List<UserCredit> findByUsers(Collection<Long> userIds) {
        return selectList(Wrappers.<UserCredit>lambdaQuery().in(UserCredit::getUserId, userIds));
    }

    @Select("SELECT score FROM user_credits WHERE user_id=#{userId} FOR UPDATE")
    Integer lock(long userId);

    default int updateScore(long userId, int score, CreditLevel level) {
        return update(null, Wrappers.<UserCredit>lambdaUpdate().eq(UserCredit::getUserId, userId)
                .set(UserCredit::getScore, score).set(UserCredit::getLevel, level));
    }
}
