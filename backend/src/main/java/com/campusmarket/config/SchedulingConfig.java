package com.campusmarket.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 开启定时任务支持。
 *
 * <p>具体的定时任务用 {@code @ConditionalOnProperty} 控制是否注册，
 * 默认只在 dev 环境运行，避免测试和本地单元测试被后台线程打扰。</p>
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
