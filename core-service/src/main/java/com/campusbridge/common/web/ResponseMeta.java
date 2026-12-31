package com.campusbridge.common.web;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResponseMeta {
    private String requestId;
    private LocalDateTime timestamp;

    public static ResponseMeta current() {
        return new ResponseMeta(TraceIdFilter.currentId(), LocalDateTime.now());
    }
}
