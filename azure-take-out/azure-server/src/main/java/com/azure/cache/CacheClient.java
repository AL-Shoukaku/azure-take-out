package com.azure.cache;

import com.azure.entity.Coupon;
import com.azure.exception.CacheBusinessException;
import com.azure.lock.KeyLock;
import com.azure.lock.LockConstants;
import com.azure.mapper.CouponMapper;
import com.azure.mapper.CouponOrderMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.redisson.client.RedisException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Component
@Slf4j
public class CacheClient {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private KeyLock keyLock;

    @Autowired
    private CouponMapper couponMapper;

    @Autowired
    private CouponOrderMapper couponOrderMapper;

    private final static DefaultRedisScript<Long> SADD_SCRIPT;

    private final static DefaultRedisScript<Long> CHECK_COUPON_SCRIPT;

    private final static DefaultRedisScript<Long> RESTORE_COUPON_RESERVATION_SCRIPT;

    private final static DefaultRedisScript<Long> INCR_STOCK_SCRIPT;

    // 初始化 lua 脚本
    static {
        SADD_SCRIPT = new DefaultRedisScript<>();
        SADD_SCRIPT.setLocation(new ClassPathResource("lua/sadd.lua"));
        SADD_SCRIPT.setResultType(Long.class);

        CHECK_COUPON_SCRIPT = new DefaultRedisScript<>();
        CHECK_COUPON_SCRIPT.setLocation(new ClassPathResource("lua/checkCoupon.lua"));
        CHECK_COUPON_SCRIPT.setResultType(Long.class);

        RESTORE_COUPON_RESERVATION_SCRIPT = new DefaultRedisScript<>();
        RESTORE_COUPON_RESERVATION_SCRIPT.setLocation(new ClassPathResource("lua/restoreCouponReservation.lua"));
        RESTORE_COUPON_RESERVATION_SCRIPT.setResultType(Long.class);

        INCR_STOCK_SCRIPT = new DefaultRedisScript<>();
        INCR_STOCK_SCRIPT.setLocation(new ClassPathResource("lua/incrStock.lua"));
        INCR_STOCK_SCRIPT.setResultType(Long.class);
    }


    /**
     * 设置带有过期时间的缓存，时间单位为秒，带有 10% 的上下浮动，避免缓存雪崩
     * @param key            缓存的键
     * @param object         缓存的对象
     * @param time           缓存的过期时间，单位为秒
     */
    public void set(String key, Object object, long time) {
        String value = serialize(object);
        long maxTime = (long) (time * 1.1); // 上浮 10%
        long minTime = (long) (time * 0.9); // 下浮 10%
        long ttl = (long) (Math.random() * (maxTime - minTime) + minTime); // 随机过期时间
        stringRedisTemplate.opsForValue().set(key, value, ttl, TimeUnit.SECONDS);
    }

    /**
     * 为 Set 写入同一个成员和过期时间，带有 10% 的上下浮动。
     * @param keys   Set 的键
     * @param value  要写入的成员
     * @param time   缓存过期时间，单位为秒
     */
    public void sadd(List<String> keys, String value, long time) {
        long maxTime = (long) (time * 1.1); // 上浮 10%
        long minTime = (long) (time * 0.9); // 下浮 10%
        long ttl = (long) (Math.random() * (maxTime - minTime) + minTime); // 随机过期时间
        stringRedisTemplate.execute(SADD_SCRIPT, keys, value, String.valueOf(ttl));
    }

    /**
     * 从 Redis 中根据 key 获取对象，如果不存在则使用 loader 加载数据并缓存，缓存时间为 ttl 秒
     * 缓存未命中时使用本地互斥锁，避免同一实例并发回源
     * @param key       缓存的键
     * @param type      对象的类型
     * @param loader    加载数据的函数
     * @param ttl       缓存的过期时间，单位为秒
     * @return          缓存的对象
     * @param <T>       对象的类型
     */
    public <T> T getOrLoad(String key, TypeReference<T> type, Supplier<T> loader, long ttl) {
        String value = stringRedisTemplate.opsForValue().get(key);
        // 缓存命中时，如果是空串就返回 null，否则反序列化为对象并返回
        if (value != null) {
            return (value.isEmpty()) ? null : deSerialize(value, type);
        }

        // 缓存未命中，尝试获取互斥锁，获取后才能加载数据并缓存，防止缓存击穿
        String lockKey = LockConstants.CACHE_LOCK_KEY_PREFIX + key;
        boolean lockAcquired = keyLock.tryLock(lockKey);

        // 获取不到锁，最多重试 5 次，每次等待 50 毫秒，检查缓存仍未命中时重试
        for (int retry = 0; retry < LockConstants.CACHE_LOCK_MAX_RETRY_COUNT && !lockAcquired; retry++) {

            try {
                Thread.sleep(50); // 等待 50 毫秒后重试
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new CacheBusinessException("缓存加载被中断", e);
            }
            value = stringRedisTemplate.opsForValue().get(key);
            if (value != null) {
                return (value.isEmpty()) ? null : deSerialize(value, type);
            }
            lockAcquired = keyLock.tryLock(lockKey);
        }
        if (!lockAcquired) {
            throw new CacheBusinessException("无法获取缓存锁！");
        }

        // 获取到锁后，先加载并缓存数据，最后释放锁
        T result = null;
        try {
            // 再次检查缓存是否已经被其他线程加载了数据，避免重复加载
            value = stringRedisTemplate.opsForValue().get(key);
            if (value != null) {
                return (value.isEmpty()) ? null : deSerialize(value, type);
            }
            // 加载数据，如果为 null，则缓存空串，避免缓存穿透，过期时间为无效数据的统一 TTL
            result = loader.get();
            if (result == null) {
                stringRedisTemplate.opsForValue().set(key, "", RedisConstants.CACHE_NULL_TTL, TimeUnit.SECONDS);
            } else {
                set(key, result, ttl);
            }
        } finally {
            // 释放锁，double check 或加载数据抛异常时也不能泄漏锁
            keyLock.unlock(lockKey);
        }
        return result;
    }

    /**
     * 删除指定 key 的缓存
     * @param key         缓存的键
     */
    public void deleteByKey(String key) {
        stringRedisTemplate.delete(key);
    }

    /**
     * 根据指定前缀删除缓存
     * @param prefix     批量删除缓存的前缀
     */
    public void deleteByPrefix(String prefix) {
         redissonClient.getKeys().deleteByPattern(prefix + "*");
    }

    /**
     * 在事务提交后删除指定 key 的缓存。
     * 调用方处于事务中时，删除被注册到事务提交之后执行——若在提交前删除，
     * 并发读会用未提交的旧数据回填缓存，导致缓存脏到 TTL；事务回滚时自动跳过删除。
     * 无事务上下文时立即删除。
     * @param key        缓存的键
     */
    public void deleteByKeyAfterCommit(String key) {
        runAfterCommit(key, () -> deleteByKey(key));
    }

    /**
     * 在事务提交后按前缀批量删除缓存，事务语义同 {@link #deleteByKeyAfterCommit(String)}。
     * @param prefix     批量删除缓存的前缀
     */
    public void deleteByPrefixAfterCommit(String prefix) {
        runAfterCommit(prefix + "*", () -> deleteByPrefix(prefix));
    }

    /**
     * 专门用于查询单张优惠券信息的方法。
     * 未命中时，会根据优惠券的活动结束时间计算过期时间。
     * @param couponId  优惠券ID
     * @return          优惠券信息
     */
    public Coupon getOrLoadCoupon(Long couponId) {
        String key = RedisConstants.COUPON_INFO_KEY_PREFIX + couponId;
        TypeReference<Coupon> type = new TypeReference<>() {};
        Supplier<Coupon> loader = () -> couponMapper.selectById(couponId);
        String value = stringRedisTemplate.opsForValue().get(key);
        // 缓存命中时，如果是空串就返回 null，否则反序列化为对象并返回
        if (value != null) {
            return (value.isEmpty()) ? null : deSerialize(value, type);
        }

        // 缓存未命中，尝试获取互斥锁，获取后才能加载数据并缓存，防止缓存击穿
        String lockKey = LockConstants.CACHE_LOCK_KEY_PREFIX + key;
        boolean lockAcquired = keyLock.tryLock(lockKey);

        // 获取不到锁，最多重试 5 次，每次等待 50 毫秒，检查缓存仍未命中时重试
        for (int retry = 0; retry < LockConstants.CACHE_LOCK_MAX_RETRY_COUNT && !lockAcquired; retry++) {

            try {
                Thread.sleep(50); // 等待 50 毫秒后重试
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new CacheBusinessException("缓存加载被中断", e);
            }
            value = stringRedisTemplate.opsForValue().get(key);
            if (value != null) {
                return (value.isEmpty()) ? null : deSerialize(value, type);
            }
            lockAcquired = keyLock.tryLock(lockKey);
        }
        if (!lockAcquired) {
            throw new CacheBusinessException("无法获取缓存锁！");
        }

        // 获取到锁后，先加载并缓存数据，最后释放锁
        Coupon result = null;
        try {
            // 再次检查缓存是否已经被其他线程加载了数据，避免重复加载
            value = stringRedisTemplate.opsForValue().get(key);
            if (value != null) {
                return (value.isEmpty()) ? null : deSerialize(value, type);
            }
            // 加载数据，如果为 null，则缓存空串，避免缓存穿透，过期时间为无效数据的统一 TTL
            result = loader.get();
            if (result == null) {
                stringRedisTemplate.opsForValue().set(key, "", RedisConstants.CACHE_NULL_TTL, TimeUnit.SECONDS);
            } else {
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime endTime = result.getEndTime();
                long ttl = (long) (Duration.between(now, endTime).getSeconds() * 1.2); // 上浮 20%，确保在活动结束以后过期
                ttl = Math.max(ttl, RedisConstants.CACHE_COUPON_INFO_MIN_TTL); // 最短过期时间为 60 秒，防止过短或活动已经过期
                set(key, result, ttl);
            }
        } finally {
            // 释放锁，double check 或加载数据抛异常时也不能泄漏锁
            keyLock.unlock(lockKey);
        }
        return result;
    }

    /**
     * 原子预扣领券或购券库存，领券事务回滚后恢复本次预扣。
     * @param couponId           优惠券 ID
     * @param userId             用户 ID
     * @param reservationNumber  领券券号或购券订单号
     * @param couponType         优惠券类型
     * @return                   0 表示成功，-1 表示库存不足，-2 表示已领取，-3 表示缓存不可用
     */
    public Long checkAndDecrStock(Long couponId, Long userId, String reservationNumber, Integer couponType) {
        boolean claim = Coupon.TYPE_FULL_REDUCTION.equals(couponType);
        if (claim && !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("领券预扣需要事务同步");
        }

        String stockKey = RedisConstants.COUPON_STOCK_KEY_PREFIX + couponId;
        String userKey = RedisConstants.COUPON_USER_KEY_PREFIX + couponId;
        List<String> keys = claim
                ? List.of(stockKey, userKey)
                : List.of(stockKey, userKey, RedisConstants.COUPON_ORDER_KEY_PREFIX + couponId);
        String reservation = claim ? "claim:" + reservationNumber : reservationNumber;
        String user = userId.toString();
        Long result = null;
        try {
            result = stringRedisTemplate.execute(CHECK_COUPON_SCRIPT, keys, user, reservation);
            return result;
        } finally {
            if (claim && (result == null || result == 0L)) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_UNKNOWN) {
                            log.warn("领券事务结果未知，券ID={}，用户ID={}，预扣标记={}", couponId, userId, reservation);
                            return;
                        }
                        if (status != STATUS_ROLLED_BACK) {
                            return;
                        }
                        try {
                            Long restored = stringRedisTemplate.execute(
                                    RESTORE_COUPON_RESERVATION_SCRIPT, keys, user, reservation);
                            if (restored == null || restored < 0) {
                                log.error("领券回滚后恢复预扣失败，券ID={}，用户ID={}，预扣标记={}，结果={}",
                                        couponId, userId, reservation, restored);
                            }
                        } catch (DataAccessException | RedisException e) {
                            log.error("领券回滚后恢复预扣异常，券ID={}，用户ID={}，预扣标记={}",
                                    couponId, userId, reservation, e);
                        }
                    }
                });
            }
        }
    }

    /**
     * 检查购券预扣标记。订单号 Set 缺失时让建单重试。
     */
    public boolean hasCouponReservation(Long couponId, String orderNumber) {
        String key = RedisConstants.COUPON_ORDER_KEY_PREFIX + couponId;
        if (Boolean.TRUE.equals(stringRedisTemplate.opsForSet().isMember(key, orderNumber))) {
            return true;
        }
        if (!Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
            throw new CacheBusinessException("购券订单预扣缓存缺失，券ID=" + couponId);
        }
        return false;
    }

    /**
     * 持有订单号锁期间查询订单，并恢复尚未建单的购券预扣。
     * @param couponId     优惠券 ID
     * @param userId       原购券用户 ID
     * @param orderNumber  原购券订单号
     * @return             1 表示已恢复，0 表示订单已存在或预扣不存在，-3 表示缓存缺失或用户标记异常
     */
    public Long restoreCouponReservation(Long couponId, Long userId, String orderNumber) {
        String lockKey = LockConstants.COUPON_ORDER_LOCK_KEY_PREFIX + orderNumber;
        keyLock.lock(lockKey);
        try {
            // 只有数据库中没有订单时才能补偿
            if (couponOrderMapper.selectByNumberAndUserId(orderNumber, userId) != null) {
                return 0L;
            }
            List<String> keys = List.of(
                    RedisConstants.COUPON_STOCK_KEY_PREFIX + couponId,
                    RedisConstants.COUPON_USER_KEY_PREFIX + couponId,
                    RedisConstants.COUPON_ORDER_KEY_PREFIX + couponId);
            return stringRedisTemplate.execute(
                    RESTORE_COUPON_RESERVATION_SCRIPT, keys, userId.toString(), orderNumber);
        } finally {
            keyLock.unlock(lockKey);
        }
    }

    /**
     * 事务提交后恢复优惠券库存；key 不存在时跳过，存在时保留原 TTL。
     * 无事务时立即执行。失败只记录日志，不重试，避免响应丢失时重复加库存。
     * @param key   优惠券库存的 Redis key
     */
    public void incrStockAfterCommit(String key) {
        Runnable increase = () -> {
            try {
                stringRedisTemplate.execute(INCR_STOCK_SCRIPT, Collections.singletonList(key));
            } catch (DataAccessException | RedisException e) {
                log.error("数据库已提交，Redis 恢复优惠券库存失败，key：{}", key, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    increase.run();
                }
            });
        } else {
            increase.run();
        }
    }

    /** 有活跃事务时把删除动作挂到 afterCommit，否则立即执行 */
    private void runAfterCommit(String target, Runnable delete) {
        Runnable deleteWithRetry = () -> deleteWithRetry(target, delete);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteWithRetry.run();
                }
            });
        } else {
            deleteWithRetry.run();
        }
    }

    /**
     * 调用删除缓存的 Runnable，若抛出异常则重试，超过重试次数则记录异常日志
     * @param target    要删除缓存的目标，日志中使用
     * @param delete    Runnable 删除缓存的操作
     */
    private void deleteWithRetry(String target, Runnable delete) {
        for (int retry = 1; retry <= RedisConstants.DELETE_CACHE_MAX_ATTEMPTS; retry++) {
            try {
                delete.run();
                return;
            } catch(DataAccessException | RedisException e) {
                log.warn("删除缓存失败，重试中...，目标：{}，重试次数：{}", target, retry, e);

                if (retry == RedisConstants.DELETE_CACHE_MAX_ATTEMPTS) {
                    log.error("删除缓存失败，超过最大重试次数，目标：{}", target, e);
                    return;
                }

                int waitTime = (retry) * 100;
                try {
                    Thread.sleep(waitTime);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    log.error("删除缓存重试等待被中断，目标：{}，重试次数：{}", target, retry, ex);
                    return;
                }
            }
        }
    }

    /**
     * 将对象序列化为 JSON 字符串，封装 try-catch
     * @param object    要序列化的对象
     * @return          序列化后的 JSON 字符串
     */
    private String serialize(Object object) {
        try {
            return objectMapper.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            throw new CacheBusinessException("无法将对象序列化为JSON！", e);
        }
    }

    /**
     * 根据指定的 JSON 字符串反序列化为对象，封装 try-catch
     * @param value     JSON 字符串
     * @param type      反序列化后的对象类型
     * @return          反序列化后的对象
     * @param <T>       对象的类型
     */
    private <T> T deSerialize(String value, TypeReference<T> type) {
        try {
            return objectMapper.readValue(value, type);
        } catch (JsonProcessingException e) {
            throw new CacheBusinessException("无法将JSON反序列化为对象！", e);
        }
    }
}
