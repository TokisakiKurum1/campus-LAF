package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.PageResponse;
import com.campusmarket.dto.ReviewCreateRequest;
import com.campusmarket.dto.ReviewResponse;
import com.campusmarket.entity.AppUser;
import com.campusmarket.entity.Claim;
import com.campusmarket.entity.ClaimReview;
import com.campusmarket.entity.Item;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.repository.ClaimRepository;
import com.campusmarket.repository.ClaimReviewRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.service.EvaluationService;
import com.campusmarket.service.OrderStatusMachine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 交接评价实现。
 *
 * <p>评价只能由认领单的申请人发起、且认领单必须已完成；一条认领单只允许一条评价，
 * 业务层先查再插，库表 {@code uk_claim_review_claim} 作为并发兜底。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationServiceImpl implements EvaluationService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_CONTENT_LENGTH = 200;

    private final ClaimReviewRepository claimReviewRepository;
    private final ClaimRepository claimRepository;
    private final ItemRepository itemRepository;
    private final AppUserRepository appUserRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewResponse create(Long claimId, ReviewCreateRequest request, Long currentUserId) {
        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "认领单不存在"));

        if (!claim.getClaimantId().equals(currentUserId)) {
            log.warn("越权评价被拒绝：claimId={}, claimantId={}, currentUserId={}",
                    claimId, claim.getClaimantId(), currentUserId);
            throw new BizException(ErrorCode.NOT_OWNER, "只有申请人可以评价本次交接");
        }
        if (!OrderStatusMachine.COMPLETED.equals(claim.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "只有已完成的认领单可以评价");
        }
        if (claimReviewRepository.existsByClaimId(claimId)) {
            throw new BizException(ErrorCode.DUPLICATE, "该认领单已评价过，不能重复评价");
        }

        Item item = itemRepository.findById(claim.getItemId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "失物信息不存在"));

        // 自我评价防护：数据库层因 MySQL 限制无法用 CHECK 表达（见 V4 迁移注释），在此兜底
        if (claim.getClaimantId().equals(item.getPublisherId())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "不能评价自己");
        }

        ClaimReview review = new ClaimReview();
        review.setClaimId(claimId);
        review.setItemId(item.getId());
        review.setReviewerId(currentUserId);
        review.setRevieweeId(item.getPublisherId());
        review.setRating(request.rating());
        review.setContent(normalizeContent(request.content()));
        ClaimReview saved;
        try {
            saved = claimReviewRepository.saveAndFlush(review);
        } catch (DataIntegrityViolationException ex) {
            // uk_claim_review_claim 兜底：并发下同一认领单两条评价，后写的那条撞唯一键
            throw new BizException(ErrorCode.DUPLICATE, "该认领单已评价过，不能重复评价");
        }

        log.info("评价提交成功：claimId={}, reviewerId={}, revieweeId={}, rating={}",
                claimId, currentUserId, item.getPublisherId(), request.rating());
        return ReviewResponse.from(saved, nicknameOf(currentUserId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> listByReviewee(Long revieweeId, int page, int pageSize) {
        if (!appUserRepository.existsById(revieweeId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        int safePage = page < 1 ? 1 : page;
        PageRequest pageable = PageRequest.of(safePage - 1, normalizeSize(pageSize));
        Page<ClaimReview> reviews = claimReviewRepository.findByRevieweeIdOrderByCreatedAtDescIdDesc(revieweeId, pageable);

        Map<Long, String> nicknames = nicknameMap(reviews.getContent());
        return PageResponse.of(reviews, review -> ReviewResponse.from(review, nicknames
                .getOrDefault(review.getReviewerId(), "匿名用户")));
    }

    private String normalizeContent(String content) {
        if (content == null) {
            return null;
        }
        String trimmed = content.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > MAX_CONTENT_LENGTH ? trimmed.substring(0, MAX_CONTENT_LENGTH) : trimmed;
    }

    private String nicknameOf(Long userId) {
        return appUserRepository.findById(userId).map(AppUser::getNickname).orElse("匿名用户");
    }

    private Map<Long, String> nicknameMap(List<ClaimReview> reviews) {
        List<Long> reviewerIds = reviews.stream().map(ClaimReview::getReviewerId).distinct().toList();
        if (reviewerIds.isEmpty()) {
            return Map.of();
        }
        return appUserRepository.findAllById(reviewerIds).stream()
                .collect(Collectors.toMap(AppUser::getId, AppUser::getNickname, (a, b) -> a));
    }

    private int normalizeSize(int pageSize) {
        if (pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }
}
