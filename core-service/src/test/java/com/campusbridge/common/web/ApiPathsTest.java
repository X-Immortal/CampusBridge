package com.campusbridge.common.web;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.campusbridge.support.TestIds.uid;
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
        assertThat(paths.avatar(uid(11), uid(13))).isEqualTo(prefix + "/users/" + uid(11) + "/avatar");
        assertThat(paths.avatar(uid(11), null)).isNull();
        assertThat(paths.postImage(uid(17), uid(19))).isEqualTo(prefix + "/posts/" + uid(17) + "/images/" + uid(19));
        assertThat(paths.verificationImage(uid(23))).isEqualTo(prefix + "/verifications/" + uid(23) + "/image");
        assertThat(paths.messageImage(uid(29), uid(31), uid(32)))
                .isEqualTo(prefix + "/conversations/" + uid(29) + "/messages/" + uid(31) + "/images/" + uid(32));
        assertThat(paths.disputeImage(uid(37), uid(41)))
                .isEqualTo(prefix + "/disputes/" + uid(37) + "/images/" + uid(41));
        assertThat(paths.completionImage(uid(43), uid(47), uid(53)))
                .isEqualTo(prefix + "/tasks/" + uid(43) + "/completion/" + uid(47) + "/images/" + uid(53));
        assertThat(paths.refreshCookiePath()).isEqualTo(prefix + "/auth");
    }
}
