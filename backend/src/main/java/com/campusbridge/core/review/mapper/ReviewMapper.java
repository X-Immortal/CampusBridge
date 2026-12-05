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
import org.apache.ibatis.annotations.Select;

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

    @Select("""
            SELECT r.id,r.task_id,t.title AS task_title,r.reviewer_id,COALESCE(p.nickname,'校园用户') AS reviewer_nickname,
                   CASE WHEN p.avatar_file_id IS NOT NULL THEN CONCAT('/api/v1/users/',r.reviewer_id,'/avatar')
                   END AS reviewer_avatar_url,
                   EXISTS(SELECT 1 FROM campus_verifications cv
                          WHERE cv.verified_user_id=r.reviewer_id) AS reviewer_verified,
                   r.reviewee_role,r.rating,r.comment,r.created_at
            FROM reviews r JOIN tasks t ON t.id=r.task_id
            LEFT JOIN user_profiles p ON p.user_id=r.reviewer_id
            WHERE r.reviewee_id=#{userId} ORDER BY r.created_at DESC,r.id DESC
            """)
    Page<PublicReviewView> publicReviews(Page<PublicReviewView> page, long userId);

    @MapKey("userId")
    Map<Long, PublicReputation> publicReputations(@Param("userIds") Set<Long> userIds);
}
