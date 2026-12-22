package com.azure.lock;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class KeyLock {
    private final ConcurrentHashMap<String, LockEntry> lockMap = new ConcurrentHashMap<>();

    /** 内部类，用于存储锁对象和计数器 */
    private static class LockEntry {
        private final ReentrantLock lock = new ReentrantLock();
        private int count;
    }

    /** 按 key 加锁，阻塞式*/
    public void lock(String key) {
        retain(key).lock.lock();
    }

    /** 按 key 尝试加锁，非阻塞式 */
    public boolean tryLock(String key) {
        if (retain(key).lock.tryLock()) {
            return true;
        }
        release(key);
        return false;
    }

    /** 按 key 解锁 */
    public void unlock(String key) {
        LockEntry entry = lockMap.get(key);
        if (entry == null) {
            throw new IllegalMonitorStateException("当前线程没有持有锁");
        }
        entry.lock.unlock();
        release(key);
    }

    /** 辅助方法，根据 key 拿到锁对象，key 不存在会创建新的锁对象 */
    private LockEntry retain(String key) {
        return lockMap.compute(key, (ignored, current) -> {
            LockEntry entry = current == null ? new LockEntry() : current;
            entry.count++;
            return entry;
        });
    }

    /** 辅助方法，释放锁对象的引用计数，如果计数为 0 则从 map 中移除 */
    private void release(String key) {
        lockMap.computeIfPresent(key, (ignored, entry) -> {
            entry.count--;
            return entry.count == 0 ? null : entry;
        });
    }
}
