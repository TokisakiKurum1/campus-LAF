package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 审核业务实现。
 */
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private static final int EXPIRE_DAYS = 30;

    private final ItemRepository itemRepository;

    @Override
    @Transactional
    public ItemResponse approve(Long itemId) {
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        if (!"PENDING_REVIEW".equals(item.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "只有待审核的信息可以审核通过");
        }

        LocalDateTime now = LocalDateTime.now();
        item.setStatus("PUBLISHED");
        item.setPublishedAt(now);
        item.setExpireAt(now.plusDays(EXPIRE_DAYS));

        return ItemResponse.from(itemRepository.saveAndFlush(item));
    }
}
