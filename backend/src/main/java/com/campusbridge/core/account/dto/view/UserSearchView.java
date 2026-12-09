package com.campusbridge.core.account.dto.view;

public record UserSearchView(long userId, String nickname, String avatarUrl, String campus, boolean verified) {
}
