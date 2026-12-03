package com.campusbridge.core.discovery.mapper;

import com.campusbridge.core.discovery.dto.query.ContentQuery;
import com.campusbridge.core.discovery.dto.view.ContentItemView;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ContentMapper {
    List<ContentItemView> selectPage(ContentQuery filters);

    long count(ContentQuery filters);
}
