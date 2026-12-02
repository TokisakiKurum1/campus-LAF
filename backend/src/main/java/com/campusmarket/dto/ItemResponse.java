package com.campusmarket.dto;

import com.campusmarket.entity.Item;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 失物信息的对外视图。
 *
 * <p>只列前端需要的字段；实体不直接出 Service，避免把 {@code version}、
 * {@code rejectReason} 之类的内部字段顺带暴露出去。</p>
 */
public record ItemResponse(
        Long id,
        Long publisherId,
        String type,
        Long categoryId,
        Long locationId,
        String title,
        String description,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime eventTime,
        String contactName,
        String contactPhone,
        String status,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Shanghai")
        LocalDateTime updatedAt,
        /** 图片地址列表，按展示顺序；第一张是列表缩略图。没有图片时为空数组。 */
        List<String> images
) {

    public static ItemResponse from(Item item) {
        return from(item, List.of());
    }

    public static ItemResponse from(Item item, List<String> images) {
        return build(item, item.getContactPhone(), images);
    }

    /**
     * 公开视图：联系方式脱敏为 {@code 138****1234}。
     * 游客、其他学生、未被接受的申请人都只能看到这个版本。
     */
    public static ItemResponse fromMasked(Item item) {
        return fromMasked(item, List.of());
    }

    public static ItemResponse fromMasked(Item item, List<String> images) {
        return build(item, maskPhone(item.getContactPhone()), images);
    }

    private static ItemResponse build(Item item, String contactPhone, List<String> images) {
        return new ItemResponse(
                item.getId(),
                item.getPublisherId(),
                item.getType(),
                item.getCategoryId(),
                item.getLocationId(),
                item.getTitle(),
                item.getDescription(),
                item.getEventTime(),
                item.getContactName(),
                contactPhone,
                item.getStatus(),
                item.getCreatedAt(),
                item.getUpdatedAt(),
                images == null ? List.of() : List.copyOf(images)
        );
    }

    /** 11 位手机号保留前 3 后 4；其他长度只保留首尾各 1 位，避免泄露。 */
    static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        if (phone.length() == 11) {
            return phone.substring(0, 3) + "****" + phone.substring(7);
        }
        return phone.charAt(0) + "***" + phone.charAt(phone.length() - 1);
    }
}
