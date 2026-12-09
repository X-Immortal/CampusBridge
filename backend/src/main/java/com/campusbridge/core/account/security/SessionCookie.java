package com.campusbridge.core.account.security;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.config.SessionProperties;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SessionCookie {
    public static final String NAME = "CB-REFRESH";
    private final SessionProperties properties;
    private final ApiPaths apiPaths;

    public void write(HttpServletResponse response, String value, long remainingSeconds) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, value)
                .path(apiPaths.refreshCookiePath()).secure(properties.isCookieSecure()).httpOnly(true)
                .sameSite("Strict").maxAge(remainingSeconds).build().toString());
    }

    public void clear(HttpServletResponse response) {
        write(response, "", 0);
    }
}
