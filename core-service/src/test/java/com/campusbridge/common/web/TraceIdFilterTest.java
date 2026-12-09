package com.campusbridge.common.web;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TraceIdFilterTest {
    private static final String HEADER = "X-Trace-Id";
    private final TraceIdFilter filter = new TraceIdFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void echoesValidTraceIdAtTheLengthLimitAndClearsItAfterTheRequest() throws Exception {
        String input = "Ab9._-" + "x".repeat(58);
        request.addHeader(HEADER, input);

        filter.doFilter(request, response, (incoming, outgoing) -> {
            assertThat(incoming.getAttribute(HEADER)).isEqualTo(input);
            assertThat(TraceIdFilter.currentId()).isEqualTo(input);
            assertThat(response.getHeader(HEADER)).isEqualTo(input);
        });

        assertThat(TraceIdFilter.currentId()).isNull();
    }

    @ParameterizedTest
    @MethodSource("invalidTraceIds")
    void replacesInvalidTraceIdWithGeneratedValue(String input) throws Exception {
        request.addHeader(HEADER, input);

        filter.doFilter(request, response, (incoming, outgoing) -> {
            String generated = response.getHeader(HEADER);
            assertThat(generated).matches("tr-[0-9a-f]{12}");
            assertThat(incoming.getAttribute(HEADER)).isEqualTo(generated);
            assertThat(TraceIdFilter.currentId()).isEqualTo(generated);
        });

        assertThat(TraceIdFilter.currentId()).isNull();
    }

    @Test
    void clearsGeneratedTraceIdEvenWhenTheChainThrows() {
        var failure = new ServletException("Handler failed");
        assertThatThrownBy(() -> filter.doFilter(request, response, (incoming, outgoing) -> {
            assertThat(TraceIdFilter.currentId()).matches("tr-[0-9a-f]{12}");
            throw failure;
        })).isSameAs(failure);
        assertThat(TraceIdFilter.currentId()).isNull();
    }

    private static Stream<String> invalidTraceIds() {
        return Stream.of("", "trace id", "trace/123", "x".repeat(65));
    }
}
