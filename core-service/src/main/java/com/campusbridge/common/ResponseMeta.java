package com.campusbridge.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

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
