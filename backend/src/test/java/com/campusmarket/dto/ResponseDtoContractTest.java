package com.campusmarket.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 响应 DTO 契约：所有对外响应对象都不允许出现密码相关字段。
 *
 * <p>用反射检查 record 组件而不是扫源码文本——源码里的 Javadoc 会写
 * "刻意不包含 passwordHash"，文本匹配会把自己绊倒。</p>
 */
class ResponseDtoContractTest {

    @Test
    @DisplayName("dto 包内所有 *Response record 都不含 password 字段")
    void responseDtosDoNotExposePasswords() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(Object.class));
        Set<BeanDefinition> candidates = scanner.findCandidateComponents("com.campusmarket.dto");

        List<String> hits = new ArrayList<>();
        int checked = 0;
        for (BeanDefinition candidate : candidates) {
            Class<?> type = Class.forName(candidate.getBeanClassName());
            if (!type.getSimpleName().endsWith("Response") || !type.isRecord()) {
                continue;
            }
            checked++;
            for (RecordComponent component : type.getRecordComponents()) {
                if (component.getName().toLowerCase().contains("password")) {
                    hits.add(type.getSimpleName() + "." + component.getName());
                }
            }
        }
        assertTrue(checked >= 6, "应至少扫描到 6 个响应 record，实际 " + checked);
        assertTrue(hits.isEmpty(), "响应 DTO 中出现密码字段：" + hits);
    }

    @Test
    @DisplayName("UserResponse 的 record 组件不含密码字段")
    void userResponseHasNoPasswordComponent() {
        RecordComponent[] components = UserResponse.class.getRecordComponents();
        assertTrue(components.length > 0, "UserResponse 应为 record");
        for (RecordComponent component : components) {
            assertTrue(!component.getName().toLowerCase().contains("password"),
                    "UserResponse 不应包含字段：" + component.getName());
        }
    }
}
