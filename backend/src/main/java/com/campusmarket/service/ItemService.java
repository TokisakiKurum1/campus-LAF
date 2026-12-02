package com.campusmarket.service;

import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.dto.PageResponse;

/**
 * 失物信息业务接口（发布者视角 + 公开浏览）。
 *
 * <p>所有状态变更都必须经过 {@link ItemStatusMachine}，这里不直接写状态字符串以外的赋值逻辑。</p>
 */
public interface ItemService {

    /** 发布失物信息：草稿态直接"提交审核"，落库为待审核。 */
    ItemResponse create(ItemCreateRequest request, Long publisherId);

    /** 修改本人发布的信息：对外可见字段变更后回到待审核。 */
    ItemResponse update(Long id, ItemUpdateRequest request, Long currentUserId);

    /** 提交审核：已驳回 → 待审核（重新排队）。 */
    ItemResponse submit(Long id, Long currentUserId);

    /** 重新上架：已下架 → 待审核（下架过的信息必须重审，不能直接回到已公开）。 */
    ItemResponse relist(Long id, Long currentUserId);

    /** 公开详情：仅已公开/认领中可见，联系方式脱敏。 */
    ItemResponse detail(Long id);

    /** 公开列表：只返回已公开/认领中，支持分页、分类筛选、关键词搜索与最新发布排序。 */
    PageResponse<ItemResponse> listPublic(int page, int pageSize, Long categoryId, String keyword, String sort);

    /**
     * 我的发布：发布者本人可见全部状态（待审核、已公开、认领中、已归还、已驳回、已关闭、已下架、已过期）。
     *
     * <p>与公开列表的区别只有两条：数据范围限定 {@code publisherId}，联系方式不脱敏（本人数据）。
     */
    PageResponse<ItemResponse> listMine(int page, int pageSize, Long publisherId);

    /** 我的发布详情：同样限定本人，未公开的驳回原因等只有本人能看到。 */
    ItemResponse mineDetail(Long id, Long publisherId);
}
