package com.campusbridge.core.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.task.mapper.TaskFulfillmentMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    @Select("""
            SELECT r.* FROM reviews r JOIN task_fulfillments f ON f.id = r.fulfillment_id
            WHERE f.task_id = #{taskId} AND
            """ + TaskFulfillmentMapper.READABLE_BY_VIEWER + " ORDER BY r.created_at, r.id")
    List<Review> selectReadableForTask(Long taskId, Long viewer);

    default List<Review> selectByFulfillmentId(Long fulfillmentId) {
        return selectList(Wrappers.<Review>lambdaQuery().eq(Review::getFulfillmentId, fulfillmentId)
                .orderByAsc(Review::getCreatedAt, Review::getId));
    }

    default List<Review> selectByTaskId(Long taskId) {
        return selectList(Wrappers.<Review>lambdaQuery().eq(Review::getTaskId, taskId)
                .orderByAsc(Review::getCreatedAt, Review::getId));
    }

    default List<Review> selectByRevieweeId(Long revieweeId) {
        return selectList(Wrappers.<Review>lambdaQuery().eq(Review::getRevieweeId, revieweeId)
                .orderByDesc(Review::getCreatedAt));
    }

}
