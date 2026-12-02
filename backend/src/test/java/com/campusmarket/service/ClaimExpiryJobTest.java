package com.campusmarket.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 定时任务的"接线"测试：确认 scan() 真的把两次扫描都调了。
 *
 * <p>为什么用纯单测：这 6 行代码的价值只在调用关系，不需要数据库；
 * 而扫描逻辑本身（改状态、写原因）已由 ClaimFlowIntegrationTest 直接调 service 验证。</p>
 */
class ClaimExpiryJobTest {

    @Test
    @DisplayName("1. 每次触发都同时执行失效扫描与自动完成扫描")
    void scanRunsBothSweeps() {
        ClaimService claimService = mock(ClaimService.class);
        when(claimService.expireOverdue()).thenReturn(2);
        when(claimService.autoCompleteOverdue()).thenReturn(1);

        new ClaimExpiryJob(claimService).scan();

        verify(claimService, times(1)).expireOverdue();
        verify(claimService, times(1)).autoCompleteOverdue();
    }

    @Test
    @DisplayName("2. 没有超时数据时也要跑完两次扫描，不提前返回")
    void scanStillRunsWhenNothingExpires() {
        ClaimService claimService = mock(ClaimService.class);
        when(claimService.expireOverdue()).thenReturn(0);
        when(claimService.autoCompleteOverdue()).thenReturn(0);

        new ClaimExpiryJob(claimService).scan();

        verify(claimService, times(1)).expireOverdue();
        verify(claimService, times(1)).autoCompleteOverdue();
    }
}
