package com.campusbridge.core.account.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.dto.view.PublicTaskSummary;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PublicTaskSummaryMapper {
    @Select("""
            SELECT id,title,category,status,reward_type,deadline FROM tasks
             WHERE requester_id=#{userId} AND status IN ('OPEN','IN_PROGRESS','COMPLETED')
             ORDER BY created_at DESC,id DESC
            """)
    Page<PublicTaskSummary> list(Page<PublicTaskSummary> page, long userId);
}
