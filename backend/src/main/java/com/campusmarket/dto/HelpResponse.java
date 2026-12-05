package com.campusmarket.dto;

import java.util.List;

/**
 * 帮助页响应：按 section 分组的帮助内容。
 */
public record HelpResponse(
        List<HelpSection> sections
) {

    public record HelpSection(String section, String title, String body) {
    }
}
