package com.campusbridge;

import com.campusbridge.account.controller.AuthController;
import com.campusbridge.account.service.AuthService;
import com.campusbridge.chat.controller.ConversationController;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.config.SecurityConfig;
import com.campusbridge.task.controller.TaskController;
import com.campusbridge.task.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class CampusBridgeApplicationTests {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void coreApplicationBeansAreRegistered() {
        assertThat(applicationContext.getBean(CampusBridgeApplication.class)).isNotNull();
        assertThat(applicationContext.getBean(SecurityConfig.class)).isNotNull();
        assertThat(applicationContext.getBean(AuthController.class)).isNotNull();
        assertThat(applicationContext.getBean(TaskController.class)).isNotNull();
        assertThat(applicationContext.getBean(ConversationController.class)).isNotNull();
        assertThat(applicationContext.getBean(AuthService.class)).isNotNull();
        assertThat(applicationContext.getBean(TaskService.class)).isNotNull();
        assertThat(applicationContext.getBean(ConversationService.class)).isNotNull();
    }

    @Test
    void scheduledJobsHaveNoAutomaticExecutionInTests() {
        var jobs = applicationContext.getBean(ScheduledTaskHolder.class).getScheduledTasks();
        assertThat(jobs).isNotEmpty().allSatisfy(job -> assertThat(job.nextExecution()).as(job.toString()).isNull());
    }

    @Test
    void passwordEncoderUsesOneWayHashing() {
        String encoded = passwordEncoder.encode("Campus@12345");

        assertThat(encoded).isNotEqualTo("Campus@12345");
        assertThat(passwordEncoder.matches("Campus@12345", encoded)).isTrue();
        assertThat(passwordEncoder.matches("other-password", encoded)).isFalse();
    }
}
