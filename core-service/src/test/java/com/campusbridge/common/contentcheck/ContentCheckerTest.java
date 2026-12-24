package com.campusbridge.common.contentcheck;

import com.campusbridge.common.contentcheck.ContentChecker.HitType;
import com.campusbridge.common.contentcheck.ContentChecker.Mode;
import com.campusbridge.common.contentcheck.ContentChecker.Result;
import com.campusbridge.common.contentcheck.ContentChecker.Verdict;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class ContentCheckerTest {
    private final ContentChecker checker = new ContentChecker();

    private static final Result PASS = new Result(Verdict.PASS, HitType.NONE, null);

    @ParameterizedTest
    @CsvSource({
            "Ｖ－ｘ, vx",
            "联络 １３８－００１３－８０００, 13800138000",
            "联络 student＠example．test, student@example.test"
    })
    void identifiesNormalizedContacts(String input, String hit) {
        var rejection = new Result(Verdict.REJECT, HitType.CONTACT, hit);
        assertThat(checker.check(Mode.IMMEDIATE, input)).isEqualTo(rejection);
        assertThat(checker.check(Mode.MODERATED, "代打卡", input)).isEqualTo(rejection);
        assertThat(checker.check(Mode.MODERATED_ALLOW_CONTACT, input)).isEqualTo(PASS);
    }

    @ParameterizedTest
    @EnumSource(Mode.class)
    void redLinesOverrideReviewAndWhitelistedTextPasses(Mode mode) {
        assertThat(checker.check(mode, "代打卡", "代・考"))
                .isEqualTo(new Result(Verdict.REJECT, HitType.RED_LINE, "代考"));
        assertThat(checker.check(mode, "校园活动每日签到", "图书馆自习")).isEqualTo(PASS);
    }

    @Test
    void reviewWordsApplyOnlyToModeratedContent() {
        var review = new Result(Verdict.REVIEW, HitType.SUSPICIOUS, "代打卡");
        assertThat(checker.check(Mode.MODERATED, "代打卡")).isEqualTo(review);
        assertThat(checker.check(Mode.MODERATED_ALLOW_CONTACT, "电话 13800138000 代打卡")).isEqualTo(review);
        assertThat(checker.check(Mode.IMMEDIATE, null, "代打卡")).isEqualTo(PASS);
    }
}
