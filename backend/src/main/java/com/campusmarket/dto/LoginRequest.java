package com.campusmarket.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求：账号（学号）+ 口令。
 */
public record LoginRequest(

        @NotBlank(message = "学号不能为空")
        String studentNo,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
