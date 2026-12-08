package com.campusbridge.core.discovery.service.impl;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.discovery.dto.query.ContentQuery;
import com.campusbridge.core.discovery.dto.view.ContentItemView;
import com.campusbridge.core.discovery.enums.ContentSort;
import com.campusbridge.core.discovery.mapper.ContentMapper;
import com.campusbridge.core.discovery.mapper.ContentMapper.Filters;
import com.campusbridge.core.discovery.service.ContentService;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ContentServiceImpl implements ContentService {
    private final ContentMapper contentMapper;

    @Override
    public PagedResult<ContentItemView> listContent(ContentQuery query) {
        Set<ContentItemType> types = query.getItemTypes();
        boolean allTypes = types == null || types.isEmpty();
        String keyword = query.getKeyword();
        int page = query.getPage();
        int size = query.getSize();
        String tag = query.getTag();
        tag = tag == null || tag.isBlank() ? null : tag.strip();
        boolean includePosts = allTypes || types.contains(ContentItemType.POST);
        boolean includeTasks = tag == null && (allTypes || types.contains(ContentItemType.TASK));
        if (!includePosts && !includeTasks) {
            return new PagedResult<>(List.of(), page, size, 0L);
        }
        var filters = new Filters(includePosts, includeTasks,
                keyword == null || keyword.isBlank() ? null : keyword.strip(), tag,
                query.getSortBy() == ContentSort.DEADLINE, ((long) page - 1) * size, size);
        long total = contentMapper.count(filters);
        return new PagedResult<>(contentMapper.selectPage(filters), page, size, total);
    }
}
