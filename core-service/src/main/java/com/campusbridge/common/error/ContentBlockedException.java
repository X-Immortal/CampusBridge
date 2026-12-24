package com.campusbridge.common.error;

import com.campusbridge.common.contentcheck.ContentChecker;

public final class ContentBlockedException extends BusinessException {
    private ContentBlockedException(ContentChecker.HitType type) {
        super(ErrorCode.CONTENT_BLOCKED, type == ContentChecker.HitType.CONTACT
                ? "公开内容里不能留联系方式，请删除后再提交" : ErrorCode.CONTENT_BLOCKED.getDefaultMessage());
    }

    public static void requireAllowed(ContentChecker.Result result) {
        if (result.verdict() == ContentChecker.Verdict.REJECT) {
            throw new ContentBlockedException(result.hitType());
        }
    }
}
