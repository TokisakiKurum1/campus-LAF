package com.campusmarket.service;

import com.campusmarket.dto.UploadResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 图片上传服务：只负责校验与落盘，返回可访问的相对路径。
 */
public interface UploadService {

    /**
     * 保存一张图片：后缀白名单 + 文件头魔数 + 大小上限，UUID 重命名。
     *
     * @param file 上传文件
     * @return 包含访问路径的响应
     */
    UploadResponse store(MultipartFile file);
}
