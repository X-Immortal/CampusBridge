package com.campusbridge.core.notification.stream;

import com.campusbridge.core.account.session.SessionAccess;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.event.SessionRevoked;
import com.campusbridge.core.notification.event.NotificationChanged;
import java.util.ArrayDeque;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationStreamsTest {
    @Test
    void revocationClosesOnlyThatSessionAndDiscardsQueuedUpdatesBeforeReturning() throws Exception {
        SessionAccess sessions = mock(SessionAccess.class);
        when(sessions.active(1L, "old")).thenReturn(true);
        when(sessions.active(1L, "other")).thenReturn(true);
        var jobs = new ArrayDeque<Runnable>();
        var old = mock(SseEmitter.class);
        var second = mock(SseEmitter.class);
        var emitters = new ArrayDeque<SseEmitter>();
        emitters.add(old);
        emitters.add(second);
        var streams = new NotificationStreams(sessions, jobs::add) {
            @Override
            SseEmitter emitter() {
                return emitters.removeFirst();
            }
        };
        streams.open(1L, "old");
        streams.open(1L, "other");
        streams.changed(new NotificationChanged(1L, "notification.created", 3));
        streams.revoke(new SessionRevoked(1L, "old"));
        verify(old).complete();
        streams.heartbeat();
        while (!jobs.isEmpty()) {
            jobs.remove().run();
        }
        verify(old, never()).send(any(SseEmitter.SseEventBuilder.class));
        verify(second, times(3)).send(any(SseEmitter.SseEventBuilder.class));
        verify(second, never()).complete();
    }

    @Test
    void staleHandshakeAndSlowClientAreClosedWithoutEvictingOtherSessions() {
        var emitter = mock(SseEmitter.class);
        var jobs = new ArrayDeque<Runnable>();
        var streams = new NotificationStreams((id, sid) -> "valid".equals(sid), jobs::add) {
            @Override
            SseEmitter emitter() {
                return emitter;
            }
        };
        assertThatThrownBy(() -> streams.open(1L, "stale")).isInstanceOf(BusinessException.class);
        streams.open(1L, "valid");
        for (int i = 0; i < 70; i++) {
            streams.changed(new NotificationChanged(1L, "notification.created", i));
        }
        verify(emitter, times(2)).complete();
    }
}
