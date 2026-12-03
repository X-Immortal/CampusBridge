package com.campusbridge.core.service;

import java.time.LocalDateTime;

public interface TaskTimeoutService {
    int processTimeouts(LocalDateTime now);
}
