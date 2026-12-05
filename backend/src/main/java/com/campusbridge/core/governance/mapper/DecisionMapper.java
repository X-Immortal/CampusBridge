package com.campusbridge.core.governance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.governance.entity.ModerationDecision;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DecisionMapper extends BaseMapper<ModerationDecision> {
}
