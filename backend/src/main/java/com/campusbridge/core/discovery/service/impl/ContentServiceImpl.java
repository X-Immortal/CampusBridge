package com.campusbridge.core.discovery.service.impl;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.discovery.dto.query.ContentQuery;
import com.campusbridge.core.discovery.dto.view.ContentItemView;
import com.campusbridge.core.discovery.enums.ContentSort;
import com.campusbridge.core.discovery.mapper.ContentMapper;
import com.campusbridge.core.discovery.mapper.ContentMapper.Filters;
import com.campusbridge.core.discovery.service.ContentService;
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
        var filters = new Filters(allTypes || types.contains(ContentItemType.POST),
                allTypes || types.contains(ContentItemType.TASK),
                keyword == null || keyword.isBlank() ? null : keyword.strip(),
                query.getSortBy() == ContentSort.DEADLINE, ((long) page - 1) * size, size);
        long total = contentMapper.count(filters);
        return new PagedResult<>(contentMapper.selectPage(filters), page, size, total);
    }
}
