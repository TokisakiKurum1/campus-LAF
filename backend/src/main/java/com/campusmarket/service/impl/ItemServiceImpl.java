package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.entity.Attachment;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Claim;
import com.campusmarket.repository.AttachmentRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
    private final ClaimRepository claimRepository;

    /** 关闭前检查：这些状态的认领单代表"还有人在等/已确认"，不能直接关闭信息。 */
    private static final List<String> ACTIVE_CLAIM_STATUSES = List.of("PENDING", "ACCEPTED");
    /** 可复制再发布的源状态：已关闭 / 已过期 / 已驳回。 */
    private static final Set<String> DUPLICABLE_STATUSES = Set.of("CLOSED", "EXPIRED", "REJECTED");
    /** 续期窗口：到期前 3 天内（或已过期但还没被扫到）才允许。 */
    private static final int RENEW_WINDOW_DAYS = 3;
    /** 一次续期顺延的天数，与审核通过时一致。 */
    private static final int RENEW_DAYS = 30;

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
    @Transactional
    public ItemResponse close(Long id, String reason, Long currentUserId) {
        Item item = requireOwned(id, currentUserId);
        // 先做状态校验，再做认领单校验：状态不允许时直接 40901，不必多查一次
        String next = ItemStatusMachine.next(item.getStatus(), Action.CLOSE);
        List<Claim> activeClaims = claimRepository.findByItemIdAndStatusIn(id, ACTIVE_CLAIM_STATUSES);
        if (!activeClaims.isEmpty()) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该信息还有进行中的认领申请，请先处理后再关闭");
        }
        item.setStatus(next);
        item.setCloseReason(reason == null || reason.isBlank() ? "发布者主动关闭" : reason.trim());
        Item saved = itemRepository.saveAndFlush(item);
        log.info("[Item] 关闭信息：itemId={}，operatorId={}，status={}",
                saved.getId(), currentUserId, saved.getStatus());
        return ItemResponse.from(saved, imagesOf(saved.getId()));
    }

    @Override
    @Transactional
    public ItemResponse duplicate(Long id, Long currentUserId) {
        Item source = requireOwned(id, currentUserId);
        if (!DUPLICABLE_STATUSES.contains(source.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "只有已关闭、已过期或已驳回的信息可以复制再发布");
        }
        Item copy = new Item();
        copy.setPublisherId(currentUserId);
        copy.setType(source.getType());
        copy.setCategoryId(source.getCategoryId());
        copy.setLocationId(source.getLocationId());
        copy.setTitle(source.getTitle());
        copy.setDescription(source.getDescription());
        copy.setEventTime(source.getEventTime());
        copy.setContactName(source.getContactName());
        copy.setContactPhone(source.getContactPhone());
        // 新记录重新走审核，不继承上一条的发布时间与到期时间
        copy.setStatus(ItemStatusMachine.next(ItemStatusMachine.DRAFT, Action.SUBMIT));

        Item saved = itemRepository.saveAndFlush(copy);
        // 图片跟着复制一份，attachment 的 owner_id 指向新记录
        List<String> images = imagesOf(source.getId());
        persistImages(saved.getId(), images);
        log.info("[Item] 复制再发布：sourceId={}，newId={}，operatorId={}，images={}",
                source.getId(), saved.getId(), currentUserId, images.size());
        return ItemResponse.from(saved, images);
    }

    @Override
    @Transactional
    public ItemResponse renew(Long id, Long currentUserId) {
        Item item = requireOwned(id, currentUserId);
        if (!ItemStatusMachine.PUBLIC_STATUSES.contains(item.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "只有已公开或认领中的信息可以续期");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireAt = item.getExpireAt();
        if (expireAt != null && expireAt.isAfter(now.plusDays(RENEW_WINDOW_DAYS))) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "到期前 3 天内才可续期");
        }
        // 过期扫描还没跑的情况下，从当前时间重新起算，避免续期后仍然是过去时间
        LocalDateTime base = (expireAt == null || expireAt.isBefore(now)) ? now : expireAt;
        item.setExpireAt(base.plusDays(RENEW_DAYS));
        Item saved = itemRepository.saveAndFlush(item);
        log.info("[Item] 续期：itemId={}，operatorId={}，expireAt={}",
                saved.getId(), currentUserId, saved.getExpireAt());
        return ItemResponse.from(saved, imagesOf(saved.getId()));
    }

    @Override
    @Transactional
    public int expireOverdue() {
        List<Item> overdue = itemRepository.findByStatusInAndExpireAtBefore(
                ItemStatusMachine.PUBLIC_STATUSES, LocalDateTime.now());
        for (Item item : overdue) {
            item.setStatus(ItemStatusMachine.next(item.getStatus(), Action.EXPIRE));
        }
        if (!overdue.isEmpty()) {
            itemRepository.saveAll(overdue);
            log.info("[Item] 过期扫描：{} 条已公开/认领中的信息置为已过期", overdue.size());
        }
        return overdue.size();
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
    public PageResponse<ItemResponse> listPublic(int page, int pageSize, Long categoryId, String keyword, String type,
                                                 Long locationId, LocalDate dateFrom, LocalDate dateTo, String sort) {
        Sort.Direction direction;
        if (sort == null || sort.isBlank() || "latest".equals(sort)) {
            direction = Sort.Direction.DESC;
        } else if ("oldest".equals(sort)) {
            direction = Sort.Direction.ASC;
        } else {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "暂不支持该排序方式");
        }

        PageRequest pageable = PageRequest.of(
                normalizePage(page),
                normalizePageSize(pageSize),
                Sort.by(direction, "publishedAt").and(Sort.by(direction, "id"))
        );

        org.springframework.data.domain.Page<Item> result =
                itemRepository.searchPublic(
                        categoryId,
                        normalizeKeyword(type),
                        locationId,
                        normalizeKeyword(keyword),
                        dateFrom == null ? null : dateFrom.atStartOfDay(),
                        dateTo == null ? null : dateTo.atTime(23, 59, 59),
                        pageable);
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
