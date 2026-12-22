package com.azure.lock;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class KeyLock {
    private final ConcurrentHashMap<String, LockEntry> lockMap = new ConcurrentHashMap<>();

    private static class LockEntry {
        ReentrantLock lock = new ReentrantLock();
        int count = 0;
    }

    public void lock(String key) {
        LockEntry lockEntry = lockMap.compute(key, (k, v) -> {
            LockEntry entry = (v == null) ? new LockEntry() : v;
            entry.count++;
            return entry;
        });
        lockEntry.lock.lock();
    }

    public void unlock(String key) {
        LockEntry entry = lockMap.get(key);
        if (entry == null) {
            throw new IllegalMonitorStateException("当前线程没有持有锁");
        }
        entry.lock.unlock();
        lockMap.compute(key, (k, v) -> {
            v.count--;
            return (v.count == 0) ? null : v;
        });
    }
}
