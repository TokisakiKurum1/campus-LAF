package com.campusmarket.service;

import com.campusmarket.dto.MessageResponse;
import com.campusmarket.dto.PageResponse;

/**
 * 站内消息：系统通知的写入与本人消息的读取。
 */
public interface MessageService {

    /** 系统通知：写一条消息（由认领状态变化等服务内部调用）。 */
    void notify(Long recipientId, String type, String title, String body, String refType, Long refId);

    /** 我的消息：按时间倒序分页。 */
    PageResponse<MessageResponse> list(Long recipientId, int page, int pageSize);

    /** 未读数（顶栏红点用）。 */
    long unreadCount(Long recipientId);

    /** 标记单条已读；不是自己的消息按 404 处理，避免探测。 */
    MessageResponse markRead(Long id, Long recipientId);

    /** 全部标记已读，返回影响条数。 */
    int markAllRead(Long recipientId);
}
