package com.campusbridge.common;

import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.contentcheck.ContentChecker.Mode;
import com.campusbridge.common.contentcheck.ContentChecker.Verdict;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContentCheckerTest {
    private final ContentChecker checker = new ContentChecker();

    @Test
    void directRejectionTakesPrecedenceAcrossFields() {
        assertThat(checker.check(Mode.MODERATED, "代打卡", "Ｖ－ｘ").verdict()).isEqualTo(Verdict.REJECT);
        assertThat(checker.check(Mode.IMMEDIATE, "联系 １３８-００１３-８０００").verdict()).isEqualTo(Verdict.REJECT);
        assertThat(checker.check(Mode.IMMEDIATE, "联系 student＠example．test").verdict()).isEqualTo(Verdict.REJECT);
        assertThat(checker.check(Mode.IMMEDIATE, "代 考").verdict()).isEqualTo(Verdict.REJECT);
    }

    @Test
    void reviewWordsApplyOnlyToModeratedContent() {
        assertThat(checker.check(Mode.MODERATED, "代打卡").verdict()).isEqualTo(Verdict.REVIEW);
        assertThat(checker.check(Mode.IMMEDIATE, null, "签到").verdict()).isEqualTo(Verdict.PASS);
        assertThat(checker.check(Mode.MODERATED, "每日签到").verdict()).isEqualTo(Verdict.PASS);
        assertThat(checker.check(Mode.MODERATED, "图书馆自习").verdict()).isEqualTo(Verdict.PASS);
    }
}
