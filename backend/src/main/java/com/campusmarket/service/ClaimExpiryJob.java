package com.campusmarket.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 认领单超时任务：每 10 分钟跑一次。
 *
 * <ol>
 *   <li>超过 48 小时没人处理的待处理申请 → 已失效（TIMEOUT）；</li>
 *   <li>一方确认后 48 小时内另一方没响应 → 自动完成（auto_completed = true）。</li>
 * </ol>
 *
 * <p>由 {@code app.scheduler.enabled} 控制是否注册，默认关闭，
 * 只有 dev 环境开启，测试上下文不会启动后台线程。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.scheduler", name = "enabled", havingValue = "true")
public class ClaimExpiryJob {

    private final ClaimService claimService;

    @Scheduled(fixedRate = 600_000)
    public void scan() {
        int expired = claimService.expireOverdue();
        int autoCompleted = claimService.autoCompleteOverdue();
        if (expired > 0 || autoCompleted > 0) {
            log.info("认领单超时扫描：失效 {} 条，自动完成 {} 条", expired, autoCompleted);
        }
    }
}
