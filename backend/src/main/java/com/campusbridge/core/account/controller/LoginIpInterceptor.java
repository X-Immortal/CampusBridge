package com.campusbridge.core.account.controller;

import com.campusbridge.core.account.session.LoginThrottle;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class LoginIpInterceptor implements HandlerInterceptor {
    private final LoginThrottle throttle;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("POST".equals(request.getMethod())) {
            throttle.checkIp(request.getRemoteAddr());
        }
        return true;
    }
}
