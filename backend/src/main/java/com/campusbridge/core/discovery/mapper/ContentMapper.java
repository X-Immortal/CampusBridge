package com.campusbridge.core.discovery.mapper;

import com.campusbridge.core.discovery.dto.view.ContentItemView;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ContentMapper {
    record Filters(boolean includePosts, boolean includeTasks, String keyword, String tag,
                   boolean orderByDeadline, long offset, int limit) {
    }

    List<ContentItemView> selectPage(Filters filters);

    long count(Filters filters);
}
