package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.CloseItemRequest;
import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.security.AuthUser;
import com.campusmarket.service.ItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;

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

    /** 公开列表：分页 + 分类/类型/地点/关键词/发生时间区间筛选 + 最新/最早排序。 */
    @GetMapping
    public ApiResponse<PageResponse<ItemResponse>> list(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int pageSize,
                                                        @RequestParam(required = false) Long categoryId,
                                                        @RequestParam(required = false) String type,
                                                        @RequestParam(required = false) Long locationId,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false)
                                                        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                                        @RequestParam(required = false)
                                                        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                                        @RequestParam(defaultValue = "latest") String sort) {
        return ApiResponse.ok(itemService.listPublic(
                page, pageSize, categoryId, keyword, type, locationId, dateFrom, dateTo, sort));
    }

    /** 公开详情：只对已公开/认领中可见，联系方式脱敏。 */
    @GetMapping("/{id}")
    public ApiResponse<ItemResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(itemService.detail(id));
    }

    /**
     * 我的发布：全部状态、联系方式不脱敏，按创建时间倒序。
     *
     * <p>放在 {@code /{id}} 之前只是可读性考虑；Spring 的路径匹配本身优先字面量段，
     * 但 url 层必须让 {@code /api/items/mine} 走鉴权，安全配置里用了 {@code {id:[0-9]+}} 收窄公开详情。</p>
     */
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('item:read-own')")
    public ApiResponse<PageResponse<ItemResponse>> mine(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int pageSize,
                                                        @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.listMine(page, pageSize, principal.id()));
    }

    /** 我的发布详情：编辑页回填用，限本人。 */
    @GetMapping("/mine/{id}")
    @PreAuthorize("hasAuthority('item:read-own')")
    public ApiResponse<ItemResponse> mineDetail(@PathVariable Long id,
                                                @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.mineDetail(id, principal.id()));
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

    /** 关闭：已公开/已驳回 → 已关闭；有进行中的认领申请时返回 40901。 */
    @PostMapping("/{id}/close")
    @PreAuthorize("hasAuthority('item:close-own')")
    public ApiResponse<ItemResponse> close(@PathVariable Long id,
                                           @Valid @RequestBody(required = false) CloseItemRequest request,
                                           @AuthenticationPrincipal AuthUser principal) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.ok(itemService.close(id, reason, principal.id()));
    }

    /** 复制再发布：已关闭/已过期/已驳回 → 新的待审核记录（图片一并复制）。 */
    @PostMapping("/{id}/duplicate")
    @PreAuthorize("hasAuthority('item:duplicate-own')")
    public ApiResponse<ItemResponse> duplicate(@PathVariable Long id,
                                               @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.duplicate(id, principal.id()));
    }

    /** 续期：到期前 3 天内顺延 30 天。 */
    @PostMapping("/{id}/renew")
    @PreAuthorize("hasAuthority('item:renew-own')")
    public ApiResponse<ItemResponse> renew(@PathVariable Long id,
                                           @AuthenticationPrincipal AuthUser principal) {
        return ApiResponse.ok(itemService.renew(id, principal.id()));
    }
}
