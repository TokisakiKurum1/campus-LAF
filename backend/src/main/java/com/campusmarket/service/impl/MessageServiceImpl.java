package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.MessageResponse;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.entity.Message;
import com.campusmarket.repository.MessageRepository;
import com.campusmarket.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 站内消息实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private final MessageRepository messageRepository;

    @Override
    @Transactional
    public void notify(Long recipientId, String type, String title, String body, String refType, Long refId) {
        if (recipientId == null) {
            return;
        }
        Message message = new Message();
        message.setRecipientId(recipientId);
        message.setType(type);
        message.setTitle(truncate(title, 80));
        message.setBody(truncate(body, 300));
        message.setRefType(refType);
        message.setRefId(refId);
        messageRepository.save(message);
        log.info("[Message] 站内消息已写入：recipientId={}，type={}，refType={}，refId={}",
                recipientId, type, refType, refId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> list(Long recipientId, int page, int pageSize) {
        PageRequest pageable = PageRequest.of(
                page < 1 ? 0 : page - 1,
                pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<Message> result = messageRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(recipientId, pageable);
        return PageResponse.of(result, MessageResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadCount(Long recipientId) {
        return messageRepository.countByRecipientIdAndReadAtIsNull(recipientId);
    }

    @Override
    @Transactional
    public MessageResponse markRead(Long id, Long recipientId) {
        Message message = messageRepository.findByIdAndRecipientId(id, recipientId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "消息不存在"));
        if (message.getReadAt() == null) {
            message.setReadAt(LocalDateTime.now());
            messageRepository.saveAndFlush(message);
        }
        return MessageResponse.from(message);
    }

    @Override
    @Transactional
    public int markAllRead(Long recipientId) {
        return messageRepository.markAllRead(recipientId, LocalDateTime.now());
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
