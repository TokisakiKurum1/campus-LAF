package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.service.ItemService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * 失物信息业务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ItemServiceImpl implements ItemService {

    /** 允许编辑的状态：待审核、已驳回、已公开。已进入认领流程的不再允许改内容。 */
    private static final Set<String> EDITABLE_STATUSES = Set.of("PENDING_REVIEW", "REJECTED", "PUBLISHED");

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;

    @Override
    @Transactional
    public ItemResponse create(ItemCreateRequest request, Long publisherId) {
        if (!categoryRepository.existsById(request.categoryId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "分类不存在");
        }
        if (!locationRepository.existsById(request.locationId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "地点不存在");
        }

        Item item = new Item();
        item.setPublisherId(publisherId);
        item.setType(request.type());
        item.setCategoryId(request.categoryId());
        item.setLocationId(request.locationId());
        item.setTitle(request.title().trim());
        item.setDescription(request.description().trim());
        item.setEventTime(request.eventTime());
        item.setContactName(request.contactName().trim());
        item.setContactPhone(request.contactPhone().trim());
        // 先审后发：新发布一律待审核，管理员通过后才进入公开列表
        item.setStatus("PENDING_REVIEW");

        return ItemResponse.from(itemRepository.saveAndFlush(item));
    }

    @Override
    @Transactional
    public ItemResponse update(Long id, ItemUpdateRequest request, Long currentUserId) {
        Item item = itemRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        // 数据权限：只能改自己的。这里不做"管理员也放行"的开口，管理员不参与交易。
        if (!item.getPublisherId().equals(currentUserId)) {
            log.warn("越权修改被拒绝：itemId={}, ownerId={}, currentUserId={}", id, item.getPublisherId(), currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER);
        }

        if (!EDITABLE_STATUSES.contains(item.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "当前状态不可编辑，请先关闭后重新发布");
        }

        if (!categoryRepository.existsById(request.categoryId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "分类不存在");
        }
        if (!locationRepository.existsById(request.locationId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "地点不存在");
        }

        item.setTitle(request.title().trim());
        item.setDescription(request.description().trim());
        item.setCategoryId(request.categoryId());
        item.setLocationId(request.locationId());
        item.setEventTime(request.eventTime());
        item.setContactName(request.contactName().trim());
        item.setContactPhone(request.contactPhone().trim());

        // 用 saveAndFlush：@UpdateTimestamp 在 flush 时才写入，直接 save 会让响应里的 updatedAt 还是旧值。
        Item saved = itemRepository.saveAndFlush(item);
        return ItemResponse.from(saved);
    }
}
