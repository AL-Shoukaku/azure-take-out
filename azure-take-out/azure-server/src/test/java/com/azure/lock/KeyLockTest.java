package com.azure.lock;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class KeyLockTest {

    @Test
    void failedTryLockDoesNotKeepAnUnusedEntry() throws Exception {
        KeyLock keyLock = new KeyLock();
        String key = "lock:coupon:order:order-1";

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            keyLock.lock(key);
            try {
                boolean acquired = executor.submit(() -> {
                    boolean locked = keyLock.tryLock(key);
                    if (locked) {
                        keyLock.unlock(key);
                    }
                    return locked;
                }).get(5, TimeUnit.SECONDS);
                assertThat(acquired).isFalse();
            } finally {
                keyLock.unlock(key);
            }
        }

        Map<?, ?> lockMap = (Map<?, ?>) ReflectionTestUtils.getField(keyLock, "lockMap");
        assertThat(lockMap).isEmpty();
    }
}
