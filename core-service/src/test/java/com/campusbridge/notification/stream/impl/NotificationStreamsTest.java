package com.campusbridge.notification.stream.impl;

import com.campusbridge.account.service.AuthService;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.SessionRevoked;
import com.campusbridge.notification.enums.NotificationStreamEvent;
import com.campusbridge.notification.event.NotificationChanged;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class NotificationStreamsTest {
    private static AuthService sessions() {
        AuthService auth = mock(AuthService.class);
        when(auth.requireActiveSession("old", uid(1))).thenReturn(Instant.now().plusSeconds(60));
        return auth;
    }

    @Test
    void revocationClosesOnlyThatSessionAndDiscardsQueuedUpdatesBeforeReturning() throws Exception {
        AuthService sessions = sessions();
        when(sessions.requireActiveSession("other", uid(1))).thenReturn(Instant.now().plusSeconds(60));
        var jobs = new ArrayDeque<Runnable>();
        var old = mock(SseEmitter.class);
        var second = mock(SseEmitter.class);
        var emitters = new ArrayDeque<SseEmitter>();
        emitters.add(old);
        emitters.add(second);
        var streams = new NotificationStreamsImpl(sessions, jobs::add) {
            @Override
            SseEmitter emitter(long timeout) {
                return emitters.removeFirst();
            }
        };
        streams.subscribe(uid(1), "old");
        streams.subscribe(uid(1), "other");
        streams.changed(new NotificationChanged(uid(1), NotificationStreamEvent.CREATED, 3));
        streams.revoke(new SessionRevoked(uid(1), "old"));
        verify(old, never()).complete();
        streams.heartbeat();
        verify(sessions).requireActiveSession("old", uid(1));
        verify(sessions).requireActiveSession("other", uid(1));
        verifyNoMoreInteractions(sessions);
        while (!jobs.isEmpty()) {
            jobs.remove().run();
        }
        verify(old, never()).send(any(SseEmitter.SseEventBuilder.class));
        verify(old).complete();
        verify(second, times(3)).send(any(SseEmitter.SseEventBuilder.class));
        verify(second, never()).complete();
    }

    @Test
    void staleHandshakeAndSlowClientAreClosedWithoutEvictingOtherSessions() {
        var emitter = mock(SseEmitter.class);
        var jobs = new ArrayDeque<Runnable>();
        AuthService sessions = sessions();
        when(sessions.requireActiveSession("stale", uid(1)))
                .thenThrow(new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED));
        var streams = new NotificationStreamsImpl(sessions, jobs::add) {
            @Override
            SseEmitter emitter(long timeout) {
                return emitter;
            }
        };
        assertRejected(ErrorCode.AUTHENTICATION_REQUIRED, () -> streams.subscribe(uid(1), "stale"));
        streams.subscribe(uid(1), "old");
        for (int i = 0; i < 70; i++) {
            streams.changed(new NotificationChanged(uid(1), NotificationStreamEvent.CREATED, i));
        }
        while (!jobs.isEmpty()) {
            jobs.remove().run();
        }
        verify(emitter).complete();
    }

    @Test
    void closingDuringSendDiscardsQueuedEventsAndCompletesOnlyAfterTheSendReturns() throws Exception {
        var emitter = mock(SseEmitter.class);
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var completed = new CountDownLatch(1);
        doAnswer(invocation -> {
            started.countDown();
            assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
            return null;
        }).when(emitter).send(any(SseEmitter.SseEventBuilder.class));
        doAnswer(invocation -> {
            completed.countDown();
            return null;
        }).when(emitter).complete();
        var pool = Executors.newSingleThreadExecutor();
        try {
            var streams = new NotificationStreamsImpl(sessions(), pool) {
                @Override
                SseEmitter emitter(long timeout) {
                    return emitter;
                }
            };
            streams.subscribe(uid(1), "old");
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            streams.changed(new NotificationChanged(uid(1), NotificationStreamEvent.CREATED, 1));
            streams.revoke(new SessionRevoked(uid(1), "old"));
            streams.stop();
            verify(emitter, never()).complete();
            release.countDown();
            assertThat(completed.await(5, TimeUnit.SECONDS)).isTrue();
            verify(emitter).send(any(SseEmitter.SseEventBuilder.class));
            verify(emitter).complete();
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void servletCompletionDisposesWithoutCompletingTheEmitterAgain() throws Exception {
        var emitter = mock(SseEmitter.class);
        var jobs = new ArrayDeque<Runnable>();
        var streams = new NotificationStreamsImpl(sessions(), jobs::add) {
            @Override
            SseEmitter emitter(long timeout) {
                return emitter;
            }
        };
        streams.subscribe(uid(1), "old");
        var callback = ArgumentCaptor.forClass(Runnable.class);
        verify(emitter).onCompletion(callback.capture());

        callback.getValue().run();
        streams.revoke(new SessionRevoked(uid(1), "old"));
        jobs.removeFirst().run();

        verify(emitter, never()).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter, never()).complete();
    }

    @Test
    void rejectedSendTaskStillClosesTheConnectionWithoutPropagatingRejection() throws Exception {
        var emitter = mock(SseEmitter.class);
        var streams = new NotificationStreamsImpl(sessions(), task -> {
            throw new RejectedExecutionException("sender full");
        }) {
            @Override
            SseEmitter emitter(long timeout) {
                return emitter;
            }
        };

        streams.subscribe(uid(1), "old");
        streams.stop();

        verify(emitter).complete();
        verify(emitter, never()).send(any(SseEmitter.SseEventBuilder.class));
    }
}
