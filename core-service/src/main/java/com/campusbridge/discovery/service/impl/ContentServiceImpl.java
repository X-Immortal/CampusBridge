package com.campusbridge.discovery.service.impl;

import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.discovery.dto.query.ContentQuery;
import com.campusbridge.discovery.dto.query.ContentTitleQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;
import com.campusbridge.discovery.dto.view.ContentTitleView;
import com.campusbridge.discovery.enums.ContentItemType;
import com.campusbridge.discovery.enums.ContentSort;
import com.campusbridge.discovery.mapper.ContentMapper.Filters;
import com.campusbridge.discovery.mapper.ContentMapper;
import com.campusbridge.discovery.service.ContentService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContentServiceImpl implements ContentService {
    private final ContentMapper contentMapper;
    private final ApiPaths apiPaths;

    @Override
    public List<ContentTitleView> titles(ContentTitleQuery query, UUID viewer) {
        if (query.getTaskIds().isEmpty() && query.getPostIds().isEmpty()
                && query.getUserIds().isEmpty() && query.getReplyIds().isEmpty()) {
            return List.of();
        }
        return contentMapper.selectTitles(query, viewer, CurrentCaller.isAdmin(viewer));
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<ContentItemView> listContent(ContentQuery query, UUID viewerId) {
        Set<ContentItemType> types = query.getItemTypes();
        boolean allTypes = types == null || types.isEmpty();
        int page = query.getPage();
        int size = query.getSize();
        String tag = normalized(query.getTag());
        boolean followingOnly = Boolean.TRUE.equals(query.getFollowingOnly());
        if (followingOnly && viewerId == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        Campus campus = query.getCampus();
        boolean taskOnly = query.getCategory() != null || campus != null || query.getRewardType() != null;
        boolean includePosts = !taskOnly && (allTypes || types.contains(ContentItemType.POST));
        boolean includeTasks = tag == null && (allTypes || types.contains(ContentItemType.TASK));
        if (!includePosts && !includeTasks) {
            return new PagedResult<>(List.of(), page, size, 0L);
        }
        var filters = new Filters(includePosts, includeTasks,
                normalized(query.getKeyword()), tag,
                followingOnly, viewerId, query.getSortBy() == ContentSort.DEADLINE,
                query.getCategory(), campus, query.getRewardType(),
                LocalDateTime.now(), ((long) page - 1) * size, size);
        long total = contentMapper.count(filters);
        var rows = contentMapper.selectPage(filters);
        return new PagedResult<>(toViews(rows), page, size, total);
    }

    private static String normalized(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private List<ContentItemView> toViews(List<ContentItemView.Row> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        var postIds = rows.stream()
                .filter(row -> row.itemType() == ContentItemType.POST)
                .map(ContentItemView.Row::sourceId)
                .toList();
        Map<UUID, List<UUID>> imagesByPost = postIds.isEmpty() ? Map.of()
                : contentMapper.selectPostImages(postIds).stream()
                        .collect(Collectors.groupingBy(ContentMapper.PostImage::postId,
                                Collectors.mapping(ContentMapper.PostImage::fileId, Collectors.toList())));
        return rows.stream()
                .map(row -> row.toView(apiPaths,
                        row.itemType() == ContentItemType.POST ? imagesByPost.get(row.sourceId()) : List.of()))
                .toList();
    }
}
