package com.campusmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 修改失物信息的入参。
 *
 * <p>类型（LOST/FOUND）创建后不可改——改成另一个语义等于换了一条信息，
 * 应该关闭后重发。</p>
 */
public record ItemUpdateRequest(

        @NotBlank(message = "标题不能为空")
        @Size(max = 80, message = "标题最多 80 个字符")
        String title,

        @NotBlank(message = "描述不能为空")
        @Size(max = 1000, message = "描述最多 1000 个字符")
        String description,

        @NotNull(message = "分类不能为空")
        Long categoryId,

        @NotNull(message = "地点不能为空")
        Long locationId,

        @NotNull(message = "事件时间不能为空")
        @PastOrPresent(message = "事件时间不能晚于当前时间")
        LocalDateTime eventTime,

        @NotBlank(message = "联系人不能为空")
        @Size(max = 40, message = "联系人最多 40 个字符")
        String contactName,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系电话格式不正确")
        String contactPhone,

        /**
         * 图片地址列表，传 null 表示"不改动现有图片"，传空数组表示"全部删除"。
         * 第一张作为列表缩略图（封面）。
         */
        @Size(max = 9, message = "最多上传 9 张图片")
        List<String> images
) {
}
