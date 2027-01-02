package com.campusbridge.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.review.dto.view.PublicReviewView;
import com.campusbridge.review.entity.Review;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    default List<Review> selectByTask(UUID taskId) {
        return selectList(Wrappers.<Review>lambdaQuery().eq(Review::getTaskId, taskId)
                .orderByAsc(Review::getCreatedAt, Review::getId));
    }

    Page<PublicReviewView.Row> publicReviews(Page<PublicReviewView.Row> page, @Param("userId") UUID userId);

    record UserRatings(UUID userId, boolean verified, double averageRating, long requesterReviewCount,
                       long providerReviewCount, double requesterPositiveRate, double providerPositiveRate) {
    }

    List<UserRatings> ratings(@Param("userIds") Set<UUID> userIds);
}
