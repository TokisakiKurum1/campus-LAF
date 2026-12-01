package com.campusmarket;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 校园失物招领 - 后端启动类。
 *
 * <p>默认（未激活 dev profile）不加载数据库相关自动配置，
 * 保证没有 MySQL 时 {@code /api/health} 也能启动与自测。</p>
 */
@SpringBootApplication
public class CampusMarketApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusMarketApplication.class, args);
    }
}
