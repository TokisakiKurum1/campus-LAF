package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.entity.Attachment;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AttachmentRepository;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 失物信息业务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ItemServiceImpl implements ItemService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int DEFAULT_PAGE_SIZE = 20;

    /** attachment 表用 owner_type + owner_id 多态关联，本模块只写 ITEM。 */
    private static final String OWNER_TYPE = "ITEM";
    private static final int MAX_IMAGES = 9;
    /** 只接受本系统上传接口产出的相对路径，防止把任意外链写进库。 */
    private static final Pattern IMAGE_URL = Pattern.compile("^/uploads/[A-Za-z0-9_-]+\\.(jpg|jpeg|png|webp)$");

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final LocationRepository locationRepository;
    private final AttachmentRepository attachmentRepository;

    @Override
    @Transactional
    public ItemResponse create(ItemCreateRequest request, Long publisherId) {
        if (!categoryRepository.existsById(request.categoryId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "分类不存在");
        }
        if (!locationRepository.existsById(request.locationId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "地点不存在");
        }
        // 先校验图片再落库：非法地址不应该留下一条没有图的幽灵记录
        List<String> images = normalizeImages(request.images());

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
        persistImages(saved.getId(), images);
        log.info("[Item] 发布失物信息：itemId={}，publisherId={}，type={}，status={}，images={}",
                saved.getId(), publisherId, saved.getType(), saved.getStatus(), images.size());
        return ItemResponse.from(saved, images);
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

        // 图片也先校验，避免"状态已迁移、图片却非法"的半成品
        List<String> images = request.images() == null ? null : normalizeImages(request.images());

        item.setTitle(request.title().trim());
        item.setDescription(request.description().trim());
        item.setCategoryId(request.categoryId());
        item.setLocationId(request.locationId());
        item.setEventTime(request.eventTime());
        item.setContactName(request.contactName().trim());
        item.setContactPhone(request.contactPhone().trim());

        // 用 saveAndFlush：@UpdateTimestamp 在 flush 时才写入，直接 save 会让响应里的 updatedAt 还是旧值。
        Item saved = itemRepository.saveAndFlush(item);
        // images 为 null 表示本次不改动图片；为空数组表示清空
        List<String> finalImages;
        if (images == null) {
            finalImages = imagesOf(saved.getId());
        } else {
            persistImages(saved.getId(), images);
            finalImages = images;
        }
        log.info("[Item] 修改失物信息：itemId={}，operatorId={}，status={}，images={}",
                saved.getId(), currentUserId, saved.getStatus(), finalImages.size());
        return ItemResponse.from(saved, finalImages);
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
        return ItemResponse.from(saved, imagesOf(saved.getId()));
    }

    @Override
    @Transactional
    public ItemResponse relist(Long id, Long currentUserId) {
        Item item = requireOwned(id, currentUserId);
        item.setStatus(ItemStatusMachine.next(item.getStatus(), Action.RELIST));
        Item saved = itemRepository.saveAndFlush(item);
        log.info("[Item] 重新上架：itemId={}，operatorId={}，status={}",
                saved.getId(), currentUserId, saved.getStatus());
        return ItemResponse.from(saved, imagesOf(saved.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public ItemResponse detail(Long id) {
        Item item = itemRepository.findById(id)
                .filter(found -> ItemStatusMachine.PUBLIC_STATUSES.contains(found.getStatus()))
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在或已下架"));
        return ItemResponse.fromMasked(item, imagesOf(item.getId()));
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

        org.springframework.data.domain.Page<Item> result =
                itemRepository.searchPublic(categoryId, normalizeKeyword(keyword), pageable);
        // 一页一次查询取回全部图片，避免逐条查（N+1）
        Map<Long, List<String>> images = imagesOfItems(result.getContent());

        return PageResponse.of(result,
                item -> ItemResponse.fromMasked(item, images.getOrDefault(item.getId(), List.of())));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> listMine(int page, int pageSize, Long publisherId) {
        PageRequest pageable = PageRequest.of(
                normalizePage(page),
                normalizePageSize(pageSize),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );
        org.springframework.data.domain.Page<Item> result =
                itemRepository.findByPublisherId(publisherId, pageable);
        Map<Long, List<String>> images = imagesOfItems(result.getContent());
        return PageResponse.of(result,
                item -> ItemResponse.from(item, images.getOrDefault(item.getId(), List.of())));
    }

    @Override
    @Transactional(readOnly = true)
    public ItemResponse mineDetail(Long id, Long publisherId) {
        Item item = itemRepository.findByIdAndPublisherId(id, publisherId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));
        return ItemResponse.from(item, imagesOf(item.getId()));
    }

    /**
     * 覆盖式写入图片：先清空再按顺序插入，第一张即列表缩略图。
     * 入参必须是已通过 {@link #normalizeImages(List)} 校验的地址。
     */
    private void persistImages(Long itemId, List<String> images) {
        attachmentRepository.deleteByOwnerTypeAndOwnerId(OWNER_TYPE, itemId);
        if (images.isEmpty()) {
            return;
        }
        List<Attachment> rows = new ArrayList<>(images.size());
        for (int i = 0; i < images.size(); i++) {
            String url = images.get(i);
            Attachment attachment = new Attachment();
            attachment.setOwnerType(OWNER_TYPE);
            attachment.setOwnerId(itemId);
            attachment.setUrl(url);
            attachment.setMimeType(mimeTypeOf(url));
            // 上传接口只回传访问地址，file_size 在库里是 NOT NULL，这里占位为 0，不参与业务判断
            attachment.setFileSize(0);
            attachment.setSortOrder(i);
            rows.add(attachment);
        }
        attachmentRepository.saveAll(rows);
    }

    private List<String> imagesOf(Long itemId) {
        return attachmentRepository.findByOwnerTypeAndOwnerIdOrderBySortOrderAscIdAsc(OWNER_TYPE, itemId)
                .stream()
                .map(Attachment::getUrl)
                .toList();
    }

    /** 列表页批量取图，返回 itemId -> 图片地址列表。 */
    private Map<Long, List<String>> imagesOfItems(Collection<Item> items) {
        List<Long> itemIds = items.stream().map(Item::getId).filter(Objects::nonNull).toList();
        if (itemIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<String>> grouped = new HashMap<>();
        for (Attachment attachment
                : attachmentRepository.findByOwnerTypeAndOwnerIdInOrderBySortOrderAscIdAsc(OWNER_TYPE, itemIds)) {
            grouped.computeIfAbsent(attachment.getOwnerId(), key -> new ArrayList<>()).add(attachment.getUrl());
        }
        return grouped;
    }

    private List<String> normalizeImages(List<String> rawImages) {
        if (rawImages == null || rawImages.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> cleaned = new LinkedHashSet<>();
        for (String raw : rawImages) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String url = raw.trim();
            if (!IMAGE_URL.matcher(url).matches()) {
                throw new BizException(ErrorCode.VALIDATION_FAILED, "图片地址不合法，请使用上传接口返回的地址");
            }
            cleaned.add(url);
        }
        if (cleaned.size() > MAX_IMAGES) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "最多上传 " + MAX_IMAGES + " 张图片");
        }
        return new ArrayList<>(cleaned);
    }

    private static String mimeTypeOf(String url) {
        String lower = url.toLowerCase();
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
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
