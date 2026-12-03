package com.campusbridge.core.mapper;

import com.campusbridge.core.dto.query.ContentQuery;
import com.campusbridge.core.dto.view.ContentItemView;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ContentMapper {
    List<ContentItemView> selectPage(ContentQuery filters);

    long count(ContentQuery filters);
}
