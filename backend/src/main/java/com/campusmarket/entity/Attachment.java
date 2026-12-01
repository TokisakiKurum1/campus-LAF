package com.campusmarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 图片附件（attachment）。多态归属（owner_type + owner_id），不建外键。
 */
@Entity
@Table(name = "attachment")
@Getter
@Setter
@NoArgsConstructor
public class Attachment extends BaseEntity {

    /** ITEM / CLAIM；上传后尚未绑定业务对象时为 NULL */
    @Column(name = "owner_type", length = 10)
    private String ownerType;

    @Column(name = "owner_id")
    private Long ownerId;

    @Column(name = "url", nullable = false, length = 500)
    private String url;

    /** 仅 image/jpeg、image/png、image/webp */
    @Column(name = "mime_type", nullable = false, length = 60)
    private String mimeType;

    /** 字节数，服务端限制 ≤ 5MB */
    @Column(name = "file_size", nullable = false)
    private Integer fileSize;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;
}
