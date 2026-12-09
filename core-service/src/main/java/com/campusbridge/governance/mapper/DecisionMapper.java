package com.campusbridge.governance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.governance.entity.ModerationDecision;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DecisionMapper extends BaseMapper<ModerationDecision> {
}
