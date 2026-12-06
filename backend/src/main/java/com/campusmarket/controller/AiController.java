package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.AiMatchResponse;
import com.campusmarket.dto.AiSuggestRequest;
import com.campusmarket.dto.AiSuggestResponse;
import com.campusmarket.service.AiMatchService;
import com.campusmarket.service.AiSuggestionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 面向发布者/访客的 AI 接口。
 *
 * <ul>
 *   <li>分类建议：属于"发布"动作的一部分，复用 {@code item:create} 权限，不新增权限点；</li>
 *   <li>可能相关：与公开详情同级，匿名可看，但只返回仍然公开的信息。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiSuggestionService aiSuggestionService;
    private final AiMatchService aiMatchService;

    @PostMapping("/suggest-category")
    @PreAuthorize("hasAuthority('item:create')")
    public ApiResponse<AiSuggestResponse> suggestCategory(@Valid @RequestBody AiSuggestRequest request) {
        return ApiResponse.ok(aiSuggestionService.suggest(request.type(), request.title(), request.description()));
    }

    @GetMapping("/items/{id}/similar")
    public ApiResponse<List<AiMatchResponse>> similar(@PathVariable Long id) {
        return ApiResponse.ok(aiMatchService.similarTo(id));
    }
}
