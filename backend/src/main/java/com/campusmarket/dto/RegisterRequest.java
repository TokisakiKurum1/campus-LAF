package com.campusmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 注册请求：学号即账号，注册后自动获得 STUDENT 角色。
 */
public record RegisterRequest(

        @NotBlank(message = "学号不能为空")
        @Pattern(regexp = "^\\d{7,12}$", message = "学号必须是 7–12 位数字")
        String studentNo,

        @NotBlank(message = "昵称不能为空")
        @Size(min = 2, max = 20, message = "昵称长度需在 2–20 个字符之间")
        String nickname,

        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 64, message = "密码长度需在 8–64 位之间")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码必须同时包含字母和数字")
        String password
) {
}
