package com.campusmarket.dto;

/**
 * 图片上传结果：id 用文件名代替（本版未落 attachment 表，绑定在发布时提交 URL）。
 *
 * @param id          文件名（含扩展名），作为后续绑定的稳定标识
 * @param url         访问路径，如 /uploads/9f0c...png
 * @param originalName 原始文件名，仅回显
 * @param size        字节数
 * @param contentType 实际探测到的类型
 */
public record UploadResponse(
        String id,
        String url,
        String originalName,
        long size,
        String contentType
) {
}
