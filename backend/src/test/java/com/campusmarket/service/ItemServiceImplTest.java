package com.campusmarket.service;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AttachmentRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.service.impl.ItemServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 失物信息业务单元测试：重点验证 Service 层的归属与状态判断。
 */
@ExtendWith(MockitoExtension.class)
class ItemServiceImplTest {

    private static final long OWNER_ID = 7L;

    @Mock
    private ItemRepository itemRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private LocationRepository locationRepository;
    @Mock
    private ClaimRepository claimRepository;
    @Mock
    private AttachmentRepository attachmentRepository;

    private ItemServiceImpl itemService;

    @BeforeEach
    void setUp() {
        itemService = new ItemServiceImpl(itemRepository, categoryRepository, locationRepository, attachmentRepository, claimRepository);
    }

    private Item existingItem(long publisherId, String status) {
        Item item = new Item();
        item.setId(11L);
        item.setPublisherId(publisherId);
        item.setType("FOUND");
        item.setCategoryId(1L);
        item.setLocationId(2L);
        item.setTitle("旧标题");
        item.setDescription("旧描述");
        item.setEventTime(LocalDateTime.now().minusHours(1));
        item.setContactName("张三");
        item.setContactPhone("13800001111");
        item.setStatus(status);
        item.setCreatedAt(LocalDateTime.now());
        return item;
    }

    private ItemUpdateRequest request() {
        return new ItemUpdateRequest("新标题", "新描述", 1L, 2L,
                LocalDateTime.now().minusHours(2), "李四", "13900002222", null);
    }

    @Test
    @DisplayName("本人修改：字段被更新并返回新值")
    void shouldUpdateOwnItem() {
        Item item = existingItem(OWNER_ID, "PUBLISHED");
        when(itemRepository.findById(11L)).thenReturn(Optional.of(item));
        when(categoryRepository.existsById(1L)).thenReturn(true);
        when(locationRepository.existsById(2L)).thenReturn(true);
        when(itemRepository.saveAndFlush(any(Item.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ItemResponse response = itemService.update(11L, request(), OWNER_ID);

        assertThat(response.title()).isEqualTo("新标题");
        assertThat(response.contactName()).isEqualTo("李四");
        assertThat(item.getDescription()).isEqualTo("新描述");
    }

    @Test
    @DisplayName("修改他人的信息：抛 BizException，错误码 10007 非本人操作（HTTP 403）")
    void shouldRejectUpdatingOthersItem() {
        Item item = existingItem(99L, "PUBLISHED");
        when(itemRepository.findById(11L)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> itemService.update(11L, request(), OWNER_ID))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_OWNER);
                    assertThat(ex.getErrorCode().getHttpStatus().value()).isEqualTo(403);
                });
    }

    @Test
    @DisplayName("信息不存在：抛 40401")
    void shouldRejectMissingItem() {
        when(itemRepository.findById(11L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> itemService.update(11L, request(), OWNER_ID))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    @DisplayName("认领中的信息修改公开字段：回到待审核（需求 §4.1：认领中修改 → 待审核）")
    void shouldSendClaimingItemBackToReview() {
        Item item = existingItem(OWNER_ID, "CLAIMING");
        when(itemRepository.findById(11L)).thenReturn(Optional.of(item));
        when(categoryRepository.existsById(1L)).thenReturn(true);
        when(locationRepository.existsById(2L)).thenReturn(true);
        when(itemRepository.saveAndFlush(any(Item.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ItemResponse response = itemService.update(11L, request(), OWNER_ID);

        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
    }

    @Test
    @DisplayName("已归还的信息不可编辑：抛 40901")
    void shouldRejectEditingReturnedItem() {
        Item item = existingItem(OWNER_ID, "RETURNED");
        when(itemRepository.findById(11L)).thenReturn(Optional.of(item));
        when(categoryRepository.existsById(1L)).thenReturn(true);
        when(locationRepository.existsById(2L)).thenReturn(true);

        assertThatThrownBy(() -> itemService.update(11L, request(), OWNER_ID))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
    }

    @Test
    @DisplayName("分类不存在：抛 40001，避免外键错误变成 500")
    void shouldRejectUnknownCategory() {
        Item item = existingItem(OWNER_ID, "PUBLISHED");
        when(itemRepository.findById(11L)).thenReturn(Optional.of(item));
        when(categoryRepository.existsById(1L)).thenReturn(false);

        assertThatThrownBy(() -> itemService.update(11L, request(), OWNER_ID))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(ex.getMessage()).isEqualTo("分类不存在");
                });
    }
}
