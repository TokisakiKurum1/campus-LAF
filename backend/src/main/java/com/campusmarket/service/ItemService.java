package com.campusmarket.service;

import com.campusmarket.dto.ItemCreateRequest;
import com.campusmarket.dto.ItemResponse;
import com.campusmarket.dto.ItemUpdateRequest;

/**
 * 失物信息业务接口。
 */
public interface ItemService {

    /** 发布失物信息：落库即为待审核状态，等管理员审核通过后才公开。 */
    ItemResponse create(ItemCreateRequest request, Long publisherId);

    /** 修改本人发布的失物信息。 */
    ItemResponse update(Long id, ItemUpdateRequest request, Long currentUserId);
}
