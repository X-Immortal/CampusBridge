package com.campusbridge.discovery.mapper;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.discovery.dto.query.ContentTitleQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;
import com.campusbridge.discovery.dto.view.ContentTitleView;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Mapper
public interface ContentMapper {
    record Filters(boolean includePosts, boolean includeTasks, String keyword, String tag,
                   boolean followingOnly, UUID viewerId, boolean orderByDeadline,
                   TaskCategory category, Campus campus, RewardType rewardType,
                   LocalDateTime now, long offset, int limit) {
    }

    record PostImage(UUID postId, UUID fileId) {
    }

    List<ContentItemView.Row> selectPage(Filters filters);

    long count(Filters filters);

    List<ContentTitleView> selectTitles(@Param("query") ContentTitleQuery query, @Param("viewer") UUID viewer,
                                        @Param("admin") boolean admin);

    List<PostImage> selectPostImages(@Param("postIds") Collection<UUID> postIds);
}
