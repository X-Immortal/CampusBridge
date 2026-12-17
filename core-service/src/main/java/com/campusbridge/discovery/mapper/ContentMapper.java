package com.campusbridge.discovery.mapper;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.discovery.dto.query.ContentTitleQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;
import com.campusbridge.discovery.dto.view.ContentTitleView;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Mapper
public interface ContentMapper {
    record Filters(boolean includePosts, boolean includeTasks, String keyword, String tag,
                   boolean followingOnly, Long viewerId, boolean orderByDeadline,
                   TaskCategory category, Campus campus, RewardType rewardType,
                   LocalDateTime now, long offset, int limit) {
    }

    record PostImage(Long postId, Long fileId) {
    }

    List<ContentItemView.Row> selectPage(Filters filters);

    long count(Filters filters);

    List<ContentTitleView> selectTitles(@Param("query") ContentTitleQuery query, @Param("viewer") long viewer,
                                        @Param("admin") boolean admin);

    List<PostImage> selectPostImages(@Param("postIds") Collection<Long> postIds);
}
