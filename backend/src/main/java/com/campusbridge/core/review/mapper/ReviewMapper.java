package com.campusbridge.core.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.review.dto.view.PublicReviewView;
import com.campusbridge.core.review.dto.view.PublicReputation;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.review.entity.Review;
import org.apache.ibatis.annotations.MapKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    default List<Review> selectByFulfillmentIds(List<Long> fulfillmentIds) {
        if (fulfillmentIds.isEmpty()) {
            return List.of();
        }
        return selectList(Wrappers.<Review>lambdaQuery().in(Review::getFulfillmentId, fulfillmentIds)
                .orderByAsc(Review::getCreatedAt, Review::getId));
    }

    Page<PublicReviewView.Row> publicReviews(Page<PublicReviewView.Row> page, @Param("userId") long userId);

    @MapKey("userId")
    Map<Long, PublicReputation> publicReputations(@Param("userIds") Set<Long> userIds);
}
