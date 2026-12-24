package com.campusbridge.support;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

public final class ConcurrentActions {
    private ConcurrentActions() {
    }

    public static <T> List<T> callTogether(Callable<T> first, Callable<T> second) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            var a = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return first.call();
            });
            var b = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return second.call();
            });
            return Arrays.asList(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    public static void runTogether(Runnable first, Runnable second) throws Exception {
        callTogether(Executors.callable(first), Executors.callable(second));
    }

    public static void assertSingleWinner(Runnable first, Runnable second, ErrorCode... rejections) throws Exception {
        var outcomes = callTogether(() -> attempt(first, rejections), () -> attempt(second, rejections));
        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
    }

    private static boolean attempt(Runnable action, ErrorCode[] rejections) {
        try {
            action.run();
            return true;
        } catch (BusinessException rejected) {
            assertThat(rejected.getErrorCode()).isIn(List.of(rejections));
            return false;
        }
    }
}
