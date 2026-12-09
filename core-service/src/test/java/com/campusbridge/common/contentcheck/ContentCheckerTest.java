package com.campusbridge.common.contentcheck;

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

    @ParameterizedTest
    @CsvSource({
            "Ｖ－ｘ, 联系方式",
            "代・考, 代考",
            "联络 １３８－００１３－８０００, 联系方式",
            "联络 student＠example．test, 联系方式"
    })
    void rejectsRedLinesAndContactDetailsDespiteNormalization(String input, String reason) {
        for (Mode mode : Mode.values()) {
            assertThat(checker.check(mode, input)).isEqualTo(new Result(Verdict.REJECT, reason));
        }
    }

    @Test
    void directRejectionTakesPrecedenceAcrossFields() {
        assertThat(checker.check(Mode.MODERATED, "代打卡", "Ｖ－ｘ"))
                .isEqualTo(new Result(Verdict.REJECT, "联系方式"));
    }

    @Test
    void reviewWordsApplyOnlyToModeratedContent() {
        assertThat(checker.check(Mode.MODERATED, "代打卡")).isEqualTo(new Result(Verdict.REVIEW, "代打卡"));
        assertThat(checker.check(Mode.IMMEDIATE, null, "代打卡")).isEqualTo(new Result(Verdict.PASS, ""));
    }

    @ParameterizedTest
    @EnumSource(Mode.class)
    void whitelistAllowsDailyCheckInInBothModes(Mode mode) {
        assertThat(checker.check(mode, "校园活动每日签到")).isEqualTo(new Result(Verdict.PASS, ""));
        assertThat(checker.check(mode, "图书馆自习")).isEqualTo(new Result(Verdict.PASS, ""));
    }
}
