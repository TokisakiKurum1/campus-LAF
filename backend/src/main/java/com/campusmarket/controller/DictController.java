package com.campusmarket.controller;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.OptionResponse;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 字典接口：分类与地点。
 *
 * <p>发布表单、列表筛选、详情展示都需要同一份字典，前端不应各自硬编码。
 * 这里只返回 {@code enabled = true} 的项，运营下线的分类不出现在下拉里。</p>
 *
 * <p>允许匿名访问：浏览页在未登录时也要能按分类筛选。</p>
 */
@RestController
@RequestMapping("/api/dict")
@RequiredArgsConstructor
public class DictController {

    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;

    /** 失物分类：证件卡片、电子设备、书籍资料等。 */
    @GetMapping("/categories")
    public ApiResponse<List<OptionResponse>> categories() {
        List<OptionResponse> options = categoryRepository.findAllByEnabledTrueOrderBySortOrderAscIdAsc()
                .stream()
                .map(category -> new OptionResponse(
                        category.getId(), category.getCode(), category.getName(), null))
                .toList();
        return ApiResponse.ok(options);
    }

    /** 地点：图书馆一楼、第一食堂等，按校区/片区分组返回。 */
    @GetMapping("/locations")
    public ApiResponse<List<OptionResponse>> locations() {
        List<OptionResponse> options = locationRepository.findAllByEnabledTrueOrderBySortOrderAscIdAsc()
                .stream()
                .map(location -> new OptionResponse(
                        location.getId(), location.getCode(), location.getName(), location.getCampusArea()))
                .toList();
        return ApiResponse.ok(options);
    }
}
