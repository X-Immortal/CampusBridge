package com.campusbridge.community.dto.request;

import java.util.List;

final class PostTags {
    private PostTags() {
    }

    static List<String> strip(List<String> tags) {
        return tags == null ? null : tags.stream().map(tag -> tag == null ? null : tag.strip()).toList();
    }
}
