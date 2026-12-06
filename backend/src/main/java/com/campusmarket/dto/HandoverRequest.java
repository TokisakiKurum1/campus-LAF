package com.campusmarket.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 交接表单入参：站内约定时间、地点与备注，不做聊天。
 *
 * <p>只有认领单进入「已接受」后双方才可填写；每次保存都会追加一条历史版本。</p>
 */
public record HandoverRequest(
        @NotNull(message = "交接时间不能为空")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime handoverTime,

        @NotBlank(message = "交接地点不能为空")
        @Size(max = 120, message = "交接地点最长 120 个字符")
        String place,

        @Size(max = 500, message = "备注最长 500 个字符")
        String note
) {
}
