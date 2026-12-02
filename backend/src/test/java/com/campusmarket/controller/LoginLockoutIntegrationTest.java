package com.campusmarket.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 登录失败限制：同一学号连续失败 5 次锁定 10 分钟，并支持调试重置。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LoginLockoutIntegrationTest {

    private static final String STUDENT_NO = "9300001";
    private static final String PASSWORD = "Abcd1234";

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc.perform(post("/api/dev/login-attempts/reset"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentNo":"%s","nickname":"锁定测试账号","password":"%s"}
                                """.formatted(STUDENT_NO, PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("连续 5 次失败后锁定，正确密码也无法登录；重置后恢复")
    void locksAfterFiveFailuresAndResetsForDebug() throws Exception {
        for (int i = 1; i <= 4; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"studentNo":"%s","password":"WrongPass1"}
                                    """.formatted(STUDENT_NO)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(40104));
        }

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentNo":"%s","password":"WrongPass1"}
                                """.formatted(STUDENT_NO)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(42901));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentNo":"%s","password":"%s"}
                                """.formatted(STUDENT_NO, PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(42901));

        mockMvc.perform(post("/api/dev/login-attempts/reset"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentNo":"%s","password":"%s"}
                                """.formatted(STUDENT_NO, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    @DisplayName("锁定窗口为 10 分钟，且可通过配置关闭")
    void lockWindowIsTenMinutesAndConfigurable() throws Exception {
        mockMvc.perform(post("/api/dev/login-attempts/reset")
                        .param("showWindow", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lockMinutes").value(10))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }
}
