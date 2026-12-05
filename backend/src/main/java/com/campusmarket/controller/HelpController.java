package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.HelpResponse;
import com.campusmarket.repository.HelpContentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 帮助页接口（公开）：取件流程、招领点地址、开放时间、常见问题。
 *
 * <p>内容由管理员维护在 help_content 表，代码里不写死文案，改文案不需要发版。</p>
 */
@RestController
@RequestMapping("/api/help")
@RequiredArgsConstructor
public class HelpController {

    private final HelpContentRepository helpContentRepository;

    @GetMapping
    public ApiResponse<HelpResponse> help() {
        HelpResponse response = new HelpResponse(
                helpContentRepository.findByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                        .map(content -> new HelpResponse.HelpSection(
                                content.getSection(), content.getTitle(), content.getBody()))
                        .toList()
        );
        return ApiResponse.ok(response);
    }
}
