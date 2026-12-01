package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.ItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 失物信息接口。
 *
 * <p>接口级权限用 {@code @PreAuthorize} 声明，方法体内不写任何角色/权限 if 判断；
 * 数据级归属仍由 Service 兜底（"有权限改信息" ≠ "有权改这一条"）。</p>
 */
@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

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
}
