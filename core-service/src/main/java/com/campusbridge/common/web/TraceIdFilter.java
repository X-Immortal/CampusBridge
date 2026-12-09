package com.campusbridge.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    private static final String MDC_KEY = "traceId";
    public static final String HEADER = "X-Trace-Id";
    private static final int MAX_LENGTH = 64;

    public static String currentId() {
        return MDC.get(MDC_KEY);
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = (String) request.getAttribute(HEADER);
        if (traceId == null) {
            traceId = request.getHeader(HEADER);
        }
        if (traceId == null || !traceId.matches("[A-Za-z0-9._-]{1," + MAX_LENGTH + "}")) {
            traceId = "tr-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        }
        request.setAttribute(HEADER, traceId);
        MDC.put(MDC_KEY, traceId);
        response.setHeader(HEADER, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }
}
