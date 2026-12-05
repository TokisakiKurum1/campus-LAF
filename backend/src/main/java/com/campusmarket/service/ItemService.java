package com.campusmarket.service;

import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.dto.PageResponse;

import java.time.LocalDate;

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

    /** 关闭：已公开/已驳回 → 已关闭；仍有进行中的认领申请时拒绝。 */
    ItemResponse close(Long id, String reason, Long currentUserId);

    /** 复制再发布：已关闭/已过期/已驳回 → 新的一条待审核记录（连同图片一起复制）。 */
    ItemResponse duplicate(Long id, Long currentUserId);

    /** 续期：已公开/认领中，到期前 3 天内或已过期未扫到时，到期时间顺延 30 天。 */
    ItemResponse renew(Long id, Long currentUserId);

    /** 定时任务：把已过期的公开信息置为已过期，返回处理条数。 */
    int expireOverdue();

    /** 公开详情：仅已公开/认领中可见，联系方式脱敏。 */
    ItemResponse detail(Long id);

    /**
     * 公开列表：只返回已公开/认领中。
     *
     * @param type        LOST / FOUND，可空
     * @param locationId  地点，可空
     * @param dateFrom    发生时间下限（含当天），可空
     * @param dateTo      发生时间上限（含当天），可空
     * @param sort        latest / oldest，默认 latest
     */
    PageResponse<ItemResponse> listPublic(int page, int pageSize, Long categoryId, String keyword, String type,
                                          Long locationId, LocalDate dateFrom, LocalDate dateTo, String sort);

    /**
     * 我的发布：发布者本人可见全部状态（待审核、已公开、认领中、已归还、已驳回、已关闭、已下架、已过期）。
     *
     * <p>与公开列表的区别只有两条：数据范围限定 {@code publisherId}，联系方式不脱敏（本人数据）。</p>
     */
    PageResponse<ItemResponse> listMine(int page, int pageSize, Long publisherId);

    /** 我的发布详情：同样限定本人，未公开的驳回原因等只有本人能看到。 */
    ItemResponse mineDetail(Long id, Long publisherId);
}
