package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.ItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 失物信息接口。
 *
 * <p>接口级权限用 {@code @PreAuthorize} 声明，方法体内不写任何角色/权限 if 判断；
 * 数据级归属仍由 Service 兜底（"有权限改信息" ≠ "有权改这一条"）。</p>
 *
 * <p>浏览类接口允许匿名访问：列表只返回已公开/认领中，详情对联系方式脱敏。</p>
 */
@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

    /** 公开列表：分页 + 分类筛选 + 关键词搜索 + 最新发布排序。 */
    @GetMapping
    public ApiResponse<PageResponse<ItemResponse>> list(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int pageSize,
                                                        @RequestParam(required = false) Long categoryId,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(defaultValue = "latest") String sort) {
        return ApiResponse.ok(itemService.listPublic(page, pageSize, categoryId, keyword, sort));
    }

    /** 公开详情：只对已公开/认领中可见，联系方式脱敏。 */
    @GetMapping("/{id}")
    public ApiResponse<ItemResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(itemService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('item:create')")
    public ApiResponse<ItemResponse> create(@Valid @RequestBody ItemCreateRequest request,
                                            @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.create(request, principal.id()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('item:update-own')")
    public ApiResponse<ItemResponse> update(@PathVariable Long id,
                                            @Valid @RequestBody ItemUpdateRequest request,
                                            @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.update(id, request, principal.id()));
    }

    /** 重新提交审核：已驳回 → 待审核。 */
    @PostMapping("/{id}/resubmit")
    @PreAuthorize("hasAuthority('item:resubmit-own')")
    public ApiResponse<ItemResponse> resubmit(@PathVariable Long id,
                                              @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.submit(id, principal.id()));
    }

    /** 重新上架：已下架 → 待审核（下架过的信息必须重审）。 */
    @PostMapping("/{id}/relist")
    @PreAuthorize("hasAuthority('item:update-own')")
    public ApiResponse<ItemResponse> relist(@PathVariable Long id,
                                            @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.relist(id, principal.id()));
    }
}
