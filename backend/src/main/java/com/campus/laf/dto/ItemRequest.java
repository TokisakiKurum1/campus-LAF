package com.campus.laf.dto;

import com.campus.laf.entity.ItemCategory;
import com.campus.laf.entity.ItemType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 新增 / 修改失物招领信息的请求体
 */
public record ItemRequest(

        @NotBlank(message = "物品名称不能为空")
        @Size(max = 80, message = "物品名称不能超过 80 个字符")
        String title,

        @NotNull(message = "请选择信息类型")
        ItemType type,

        @NotNull(message = "请选择物品分类")
        ItemCategory category,

        @NotBlank(message = "详细描述不能为空")
        @Size(max = 500, message = "详细描述不能超过 500 个字符")
        String description,

        @NotBlank(message = "地点不能为空")
        @Size(max = 120, message = "地点不能超过 120 个字符")
        String location,

        @NotNull(message = "请选择丢失 / 拾获时间")
        @PastOrPresent(message = "时间不能晚于当前时间")
        LocalDateTime eventTime,

        @NotBlank(message = "联系人不能为空")
        @Size(max = 40, message = "联系人不能超过 40 个字符")
        String contactName,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入 11 位手机号")
        String contactPhone,

        @Size(max = 500, message = "图片地址不能超过 500 个字符")
        String imageUrl
) {
}
