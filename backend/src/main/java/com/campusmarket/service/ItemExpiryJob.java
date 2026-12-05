package com.campusmarket.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 失物信息过期任务：每 30 分钟跑一次。
 *
 * <p>把「已公开 / 认领中」且 {@code expire_at} 已过的信息置为「已过期」；
 * 状态迁移走 {@link ItemStatusMachine#next} 的 EXPIRE 边，不在任务里写裸字符串。</p>
 *
 * <p>与 {@link ClaimExpiryJob} 一样由 {@code app.scheduler.enabled} 控制，
 * 默认关闭，只有 dev 环境开启。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.scheduler", name = "enabled", havingValue = "true")
public class ItemExpiryJob {

    private final ItemService itemService;

    @Scheduled(fixedRate = 1_800_000)
    public void scan() {
        int expired = itemService.expireOverdue();
        if (expired > 0) {
            log.info("[Item] 过期扫描：{} 条信息置为已过期", expired);
        }
    }
}
