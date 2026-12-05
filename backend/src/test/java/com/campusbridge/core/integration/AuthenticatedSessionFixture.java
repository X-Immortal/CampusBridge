package com.campusbridge.core.integration;

import com.campusbridge.core.account.service.RefreshSessions;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

public abstract class AuthenticatedSessionFixture {
    protected static final String SESSION = "00000000-0000-4000-8000-000000000001";
    @MockitoBean protected RefreshSessions refreshSessions;

    @BeforeEach
    void activateFixtureSession() {
        when(refreshSessions.requireActive(anyLong(), eq(SESSION))).thenReturn(Instant.now().plusSeconds(600));
    }
}
