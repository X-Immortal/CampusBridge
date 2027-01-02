package com.campusbridge.discovery.dto.view;

import com.campusbridge.discovery.enums.ContentItemType;
import java.util.UUID;

public record ContentTitleView(ContentItemType type, UUID id, String title) {
}
