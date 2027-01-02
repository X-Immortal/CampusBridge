package com.campusbridge.common.web;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ApiPathsTest {
    @ParameterizedTest
    @CsvSource({
            "'', ''",
            "'   ', ''",
            "' / ', ''",
            "/api/v1, /api/v1",
            "' api/v1/ ', /api/v1",
            "' ///api/v1/// ', /api/v1"
    })
    void buildsResourceUrlsAndRefreshCookiePathFromNormalizedContext(String contextPath, String prefix) {
        var paths = new ApiPaths(contextPath);

        assertThat(paths.serverUrl()).isEqualTo(prefix.isEmpty() ? "/" : prefix);
        assertThat(paths.avatar(11L, 13L)).isEqualTo(prefix + "/users/11/avatar");
        assertThat(paths.avatar(11L, null)).isNull();
        assertThat(paths.postImage(17L, 19L)).isEqualTo(prefix + "/posts/17/images/19");
        assertThat(paths.verificationImage(23L)).isEqualTo(prefix + "/verifications/23/image");
        assertThat(paths.messageImage(29L, 31L, 32L)).isEqualTo(prefix + "/conversations/29/messages/31/images/32");
        assertThat(paths.disputeImage(37L, 41L)).isEqualTo(prefix + "/disputes/37/images/41");
        assertThat(paths.completionImage(43L, 47L, 53L)).isEqualTo(prefix + "/tasks/43/completion/47/images/53");
        assertThat(paths.refreshCookiePath()).isEqualTo(prefix + "/auth");
    }
}
