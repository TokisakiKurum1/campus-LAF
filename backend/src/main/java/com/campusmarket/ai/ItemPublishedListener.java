package com.campusmarket.ai;

import com.campusmarket.service.AiMatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 信息发布后的异步撮合入口。
 *
 * <p>{@code AFTER_COMMIT} 保证只有审核事务真正提交后才执行；
 * 即使 AI 全链路失败，也只影响"有没有相关推荐"，不影响审核本身。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ItemPublishedListener {

    private final AiMatchService aiMatchService;

    @Async("aiExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPublished(ItemPublishedEvent event) {
        try {
            aiMatchService.matchPublished(event.itemId());
        } catch (Exception ex) {
            // 异步线程里抛异常不会有人接，这里必须自己兜住
            log.warn("[AI] 撮合任务失败：itemId={}，原因={}", event.itemId(), ex.toString());
        }
    }
}
