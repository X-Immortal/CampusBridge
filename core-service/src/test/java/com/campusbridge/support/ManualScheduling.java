package com.campusbridge.support;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.NoOpTaskScheduler;
import org.springframework.stereotype.Component;

/** Cached test contexts share a database. Tests invoke scheduled jobs explicitly to control when they run. */
@Component
@Profile("test")
final class ManualScheduling implements SchedulingConfigurer {
    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.setTaskScheduler(new NoOpTaskScheduler());
    }
}
