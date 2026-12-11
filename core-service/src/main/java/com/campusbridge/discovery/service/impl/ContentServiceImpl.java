package com.campusbridge.discovery.service.impl;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.discovery.enums.ContentItemType;
import com.campusbridge.discovery.dto.query.ContentQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;
import com.campusbridge.discovery.enums.ContentSort;
import com.campusbridge.discovery.mapper.ContentMapper;
import com.campusbridge.discovery.mapper.ContentMapper.Filters;
import com.campusbridge.discovery.service.ContentService;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ContentServiceImpl implements ContentService {
    private final ContentMapper contentMapper;
    private final ApiPaths apiPaths;

    @Override
    public PagedResult<ContentItemView> listContent(ContentQuery query, Long viewerId) {
        Set<ContentItemType> types = query.getItemTypes();
        boolean allTypes = types == null || types.isEmpty();
        String keyword = query.getKeyword();
        int page = query.getPage();
        int size = query.getSize();
        String tag = query.getTag();
        tag = tag == null || tag.isBlank() ? null : tag.strip();
        boolean followingOnly = Boolean.TRUE.equals(query.getFollowingOnly());
        if (followingOnly && viewerId == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        var category = query.getCategory();
        var campus = query.getCampus() == null || query.getCampus().isBlank() ? null : query.getCampus().strip();
        var rewardType = query.getRewardType();
        boolean wantsPosts = allTypes || types.contains(ContentItemType.POST);
        boolean wantsTasks = allTypes || types.contains(ContentItemType.TASK);
        boolean taskScoped = category != null || campus != null || rewardType != null;
        if (tag != null) {
            wantsTasks = false;
        }
        if (taskScoped) {
            wantsPosts = false;
        }
        boolean includePosts = wantsPosts;
        boolean includeTasks = wantsTasks;
        if (!includePosts && !includeTasks) {
            return new PagedResult<>(List.of(), page, size, 0L);
        }
        var filters = new Filters(includePosts, includeTasks,
                keyword == null || keyword.isBlank() ? null : keyword.strip(), tag,
                followingOnly, viewerId, query.getSortBy() == ContentSort.DEADLINE,
                category, campus, rewardType,
                ((long) page - 1) * size, size);
        long total = contentMapper.count(filters);
        var rows = contentMapper.selectPage(filters);
        return new PagedResult<>(toViews(rows), page, size, total);
    }

    private List<ContentItemView> toViews(List<ContentItemView.Row> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        var postIds = rows.stream()
                .filter(row -> row.itemType() == ContentItemType.POST)
                .map(ContentItemView.Row::sourceId)
                .toList();
        Map<Long, List<Long>> imagesByPost = postIds.isEmpty() ? Map.of()
                : contentMapper.selectPostImages(postIds).stream()
                        .collect(Collectors.groupingBy(ContentMapper.PostImage::postId,
                                Collectors.mapping(ContentMapper.PostImage::fileId, Collectors.toList())));
        return rows.stream()
                .map(row -> row.toView(apiPaths, imagesByPost.get(row.sourceId())))
                .toList();
    }
}
