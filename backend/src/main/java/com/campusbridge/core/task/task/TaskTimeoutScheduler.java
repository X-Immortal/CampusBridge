package com.campusbridge.core.task.task;

import com.campusbridge.core.task.service.TaskTimeoutService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TaskTimeoutScheduler {
    private final TaskTimeoutService timeoutService;

    @Scheduled(fixedDelayString = "${task.timeout.scan-delay-ms:60000}",
            initialDelayString = "${task.timeout.scan-initial-delay-ms:60000}")
    public void scan() {
        timeoutService.processTimeouts(LocalDateTime.now());
    }
}
