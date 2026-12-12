package com.campusbridge.discovery.dto.view;

import com.campusbridge.discovery.enums.ContentItemType;

public record ContentTitleView(ContentItemType type, long id, String title) {
}
