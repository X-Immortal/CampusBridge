package com.campusbridge.task.service;

import java.time.LocalDateTime;

public interface TaskTimeoutService {
    int processTimeouts(LocalDateTime now);
}
