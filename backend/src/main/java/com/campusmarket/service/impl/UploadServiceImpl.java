package com.campusmarket.service.impl;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.dto.UploadResponse;
import com.campusmarket.service.UploadService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 图片上传实现。
 *
 * <p>两道校验缺一不可：只看后缀挡不住改名的可执行文件，只看魔数挡不住"png 后缀 + jpg 内容"这类不一致；
 * 两者同时通过才落盘，文件名一律用 UUID 重写，避免路径穿越与覆盖。</p>
 */
@Slf4j
@Service
public class UploadServiceImpl implements UploadService {

    private static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    private final Path uploadRoot;

    public UploadServiceImpl(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public UploadResponse store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "请选择要上传的图片");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new BizException(ErrorCode.IMAGE_LIMIT_EXCEEDED, "图片不能超过 2MB");
        }

        String originalName = StringUtils.hasText(file.getOriginalFilename())
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "image";
        String extension = extensionOf(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "只允许上传 jpg、png、webp 格式的图片");
        }

        byte[] head = readHead(file);
        String detected = detectType(head);
        if (detected == null) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "文件内容不是有效的 jpg、png 或 webp 图片");
        }
        String normalizedExtension = "jpeg".equals(extension) ? "jpg" : extension;
        if (!detected.equals(normalizedExtension)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "文件后缀与图片内容不一致");
        }

        String storedName = UUID.randomUUID() + "." + normalizedExtension;
        Path target = uploadRoot.resolve(storedName).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "非法的文件名");
        }

        try {
            Files.createDirectories(uploadRoot);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            log.error("图片保存失败：{}", target, ex);
            throw new BizException(ErrorCode.SYSTEM_ERROR, "图片保存失败，请稍后重试");
        }

        return new UploadResponse(storedName, "/uploads/" + storedName, originalName, file.getSize(), file.getContentType());
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private byte[] readHead(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] buffer = new byte[12];
            int read = in.readNBytes(buffer, 0, buffer.length);
            return Arrays.copyOf(buffer, read);
        } catch (IOException ex) {
            log.error("读取上传文件失败", ex);
            throw new BizException(ErrorCode.VALIDATION_FAILED, "无法读取上传的图片");
        }
    }

    /** 按文件头识别真实类型，返回 jpg / png / webp，识别失败返回 null。 */
    private String detectType(byte[] head) {
        if (startsWith(head, JPEG_MAGIC)) {
            return "jpg";
        }
        if (startsWith(head, PNG_MAGIC)) {
            return "png";
        }
        if (head.length >= 12
                && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
