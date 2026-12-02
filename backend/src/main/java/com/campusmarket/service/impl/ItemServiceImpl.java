package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.service.ItemService;
import com.campusmarket.service.ItemStatusMachine;
import com.campusmarket.service.ItemStatusMachine.Action;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 失物信息业务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ItemServiceImpl implements ItemService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int DEFAULT_PAGE_SIZE = 20;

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
        // 先审后发：草稿态走状态机的 SUBMIT 落到"待审核"，不直接写状态字符串
        item.setStatus(ItemStatusMachine.next(ItemStatusMachine.DRAFT, Action.SUBMIT));

        Item saved = itemRepository.saveAndFlush(item);
        log.info("[Item] 发布失物信息：itemId={}，publisherId={}，type={}，status={}",
                saved.getId(), publisherId, saved.getType(), saved.getStatus());
        return ItemResponse.from(saved);
    }

    @Override
    @Transactional
    public ItemResponse update(Long id, ItemUpdateRequest request, Long currentUserId) {
        Item item = requireOwned(id, currentUserId);

        if (!categoryRepository.existsById(request.categoryId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "分类不存在");
        }
        if (!locationRepository.existsById(request.locationId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "地点不存在");
        }

        // 公开字段变更必须重审：状态机不允许的状态（如已归还/已下架）会在这里抛 40901
        item.setStatus(ItemStatusMachine.next(item.getStatus(), Action.REVERT_TO_REVIEW));

        item.setTitle(request.title().trim());
        item.setDescription(request.description().trim());
        item.setCategoryId(request.categoryId());
        item.setLocationId(request.locationId());
        item.setEventTime(request.eventTime());
        item.setContactName(request.contactName().trim());
        item.setContactPhone(request.contactPhone().trim());

        // 用 saveAndFlush：@UpdateTimestamp 在 flush 时才写入，直接 save 会让响应里的 updatedAt 还是旧值。
        Item saved = itemRepository.saveAndFlush(item);
        log.info("[Item] 修改失物信息：itemId={}，operatorId={}，status={}",
                saved.getId(), currentUserId, saved.getStatus());
        return ItemResponse.from(saved);
    }

    @Override
    @Transactional
    public ItemResponse submit(Long id, Long currentUserId) {
        Item item = requireOwned(id, currentUserId);
        item.setStatus(ItemStatusMachine.next(item.getStatus(), Action.SUBMIT));
        // 重新提交时清掉上一次的驳回原因，避免"待审核"的信息还挂着旧的驳回文案
        item.setRejectReason(null);
        Item saved = itemRepository.saveAndFlush(item);
        log.info("[Item] 重新提交审核：itemId={}，operatorId={}，status={}",
                saved.getId(), currentUserId, saved.getStatus());
        return ItemResponse.from(saved);
    }

    @Override
    @Transactional
    public ItemResponse relist(Long id, Long currentUserId) {
        Item item = requireOwned(id, currentUserId);
        item.setStatus(ItemStatusMachine.next(item.getStatus(), Action.RELIST));
        Item saved = itemRepository.saveAndFlush(item);
        log.info("[Item] 重新上架：itemId={}，operatorId={}，status={}",
                saved.getId(), currentUserId, saved.getStatus());
        return ItemResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ItemResponse detail(Long id) {
        Item item = itemRepository.findById(id)
                .filter(found -> ItemStatusMachine.PUBLIC_STATUSES.contains(found.getStatus()))
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在或已下架"));
        return ItemResponse.fromMasked(item);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> listPublic(int page, int pageSize, Long categoryId, String keyword, String sort) {
        if (sort != null && !sort.isBlank() && !"latest".equals(sort)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "暂不支持该排序方式");
        }

        PageRequest pageable = PageRequest.of(
                normalizePage(page),
                normalizePageSize(pageSize),
                Sort.by(Sort.Direction.DESC, "publishedAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );

        return PageResponse.of(
                itemRepository.searchPublic(categoryId, normalizeKeyword(keyword), pageable),
                ItemResponse::fromMasked
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> listMine(int page, int pageSize, Long publisherId) {
        PageRequest pageable = PageRequest.of(
                normalizePage(page),
                normalizePageSize(pageSize),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );
        return PageResponse.of(itemRepository.findByPublisherId(publisherId, pageable), ItemResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public ItemResponse mineDetail(Long id, Long publisherId) {
        Item item = itemRepository.findByIdAndPublisherId(id, publisherId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));
        return ItemResponse.from(item);
    }

    private Item requireOwned(Long id, Long currentUserId) {
        Item item = itemRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        if (!item.getPublisherId().equals(currentUserId)) {
            log.warn("越权操作被拒绝：itemId={}, ownerId={}, currentUserId={}", id, item.getPublisherId(), currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER);
        }
        return item;
    }

    static int normalizePage(int page) {
        return page < 1 ? 0 : page - 1;
    }

    static int normalizePageSize(int pageSize) {
        if (pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    static String normalizeKeyword(String keyword) {
        return keyword == null || keyword.isBlank() ? null : keyword.trim();
    }
}
