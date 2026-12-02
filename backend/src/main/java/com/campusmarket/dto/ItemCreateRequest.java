package com.campusmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发布失物信息的入参。
 */
public record ItemCreateRequest(
        @NotBlank(message = "类型不能为空")
        @Pattern(regexp = "LOST|FOUND", message = "类型只能是 LOST 或 FOUND")
        String type,

        @NotNull(message = "分类不能为空")
        Long categoryId,

        @NotNull(message = "地点不能为空")
        Long locationId,

        @NotBlank(message = "标题不能为空")
        @Size(max = 80, message = "标题最长 80 个字符")
        String title,

        @NotBlank(message = "描述不能为空")
        @Size(max = 1000, message = "描述最长 1000 个字符")
        String description,

        @NotNull(message = "发生时间不能为空")
        @PastOrPresent(message = "发生时间不能晚于当前时间")
        LocalDateTime eventTime,

        @NotBlank(message = "联系人不能为空")
        @Size(max = 40, message = "联系人最长 40 个字符")
        String contactName,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String contactPhone,

        /**
         * 图片地址列表，来自 {@code POST /api/uploads/image} 的返回值，
         * 第一张作为列表缩略图（封面）。不传表示没有图片。
         */
        @Size(max = 9, message = "最多上传 9 张图片")
        List<String> images
) {
}
