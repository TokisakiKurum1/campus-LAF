package com.campusmarket.security;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败次数限制（单实例内存实现）。
 *
 * <p>规则：同一「学号 + 客户端 IP」连续 5 次凭据错误后锁定 10 分钟，登录成功立即清零。</p>
 *
 * <p>为什么维度里要带 IP：只按学号锁，任何人只要知道你的学号，连输 5 次错密码
 * 就能把你锁在门外（拒绝服务）。带上来源 IP 后，攻击者只能锁住"自己这一条来源"。
 * 代价是换 IP 可绕过，因此它只是纵深防御的一层——单次校验仍是 BCrypt，
 * 且账号被禁用会立即在过滤器层生效。</p>
 *
 * <p>调试便利：{@code app.security.login-lock.enabled} 可整体关闭限流（仅建议 test/dev），
 * {@code app.security.login-lock.debug-reset} 为 true 时开放
 * {@code POST /api/dev/login-attempts/reset} 用于清空计数；生产默认都关闭。</p>
 *
 * <p>多实例部署时这份计数不共享，需要换成 Redis 或网关层限流；
 * 当前规模（单机 + 校内网）按内存实现，避免为一个计数器引入额外中间件。</p>
 */
@Component
public class LoginAttemptService {

    /** 连续失败达到该次数即锁定。 */
    public static final int MAX_FAILURES = 5;

    private final boolean enabled;

    /** 锁定时长，来自配置（默认 10 分钟）。 */
    private final Duration lockDuration;

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(
            @Value("${app.security.login-lock.enabled:true}") boolean enabled,
            @Value("${app.security.login-lock.minutes:10}") long lockMinutes) {
        this.enabled = enabled;
        this.lockDuration = Duration.ofMinutes(lockMinutes);
    }

    private record Attempt(int failures, Instant lockedUntil) {
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Duration lockDuration() {
        return lockDuration;
    }

    public long lockMinutes() {
        return lockDuration.toMinutes();
    }

    /**
     * 已锁定时直接拒绝：不查库、不比对密码（也顺带省掉一次 BCrypt 计算）。
     */
    public void ensureNotLocked(String studentNo, String clientIp) {
        if (!enabled) {
            return;
        }
        String key = key(studentNo, clientIp);
        Attempt attempt = attempts.get(key);
        if (attempt == null || attempt.lockedUntil() == null) {
            return;
        }
        if (Instant.now().isBefore(attempt.lockedUntil())) {
            throw new BizException(ErrorCode.TOO_MANY_REQUESTS,
                    "登录失败次数过多，请 " + lockMinutes() + " 分钟后再试");
        }
        // 锁已过期，清掉记录从零开始
        attempts.remove(key);
    }

    /**
     * 记一次凭据错误；达到上限转入锁定。
     *
     * @return 还剩几次机会；返回 0 表示本次已触发锁定；限流关闭时恒返回上限值
     */
    public int onFailure(String studentNo, String clientIp) {
        if (!enabled) {
            return MAX_FAILURES;
        }
        String key = key(studentNo, clientIp);
        int[] remaining = new int[1];
        attempts.compute(key, (ignored, previous) -> {
            int failures = (previous == null ? 0 : previous.failures()) + 1;
            if (failures >= MAX_FAILURES) {
                remaining[0] = 0;
                return new Attempt(0, Instant.now().plus(lockDuration));
            }
            remaining[0] = MAX_FAILURES - failures;
            return new Attempt(failures, null);
        });
        return remaining[0];
    }

    /** 登录成功：清空该来源的失败计数。 */
    public void onSuccess(String studentNo, String clientIp) {
        attempts.remove(key(studentNo, clientIp));
    }

    /** 调试用：清空所有计数（生产不开放入口）。 */
    public void resetAll() {
        attempts.clear();
    }

    /** 调试用：清空某个学号在所有来源上的计数。 */
    public void reset(String studentNo) {
        attempts.keySet().removeIf(key -> key.startsWith(studentNo + "@"));
    }

    private static String key(String studentNo, String clientIp) {
        return studentNo + "@" + (clientIp == null ? "" : clientIp);
    }
}
