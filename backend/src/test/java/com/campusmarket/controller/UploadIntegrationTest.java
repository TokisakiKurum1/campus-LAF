package com.campusmarket.controller;

import com.campusmarket.entity.AppUser;
import com.campusmarket.repository.AppUserRepository;
import com.campusmarket.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 图片上传接口：三类校验（后缀白名单、魔数一致性、2MB 上限）与权限。
 *
 * <p>测试把落盘目录指到 target/test-uploads，避免污染仓库里的 uploads/。</p>
 */
@SpringBootTest(properties = "app.upload.dir=target/test-uploads")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UploadIntegrationTest {

    private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Value("${app.upload.dir}")
    private String uploadDir;

    private AppUser student;
    private AppUser admin;

    @BeforeEach
    void setUp() {
        appUserRepository.deleteAll();
        String hash = passwordEncoder.encode("Test@1234");
        student = appUserRepository.saveAndFlush(newUser("9000501", "上传测试学生", "STUDENT", hash));
        admin = appUserRepository.saveAndFlush(newUser("9000502", "上传测试管理员", "ADMIN", hash));
    }

    @Test
    @DisplayName("1. 正常 png：200，返回 UUID 文件名且文件真实落盘")
    void uploadPng() throws Exception {
        long before = fileCount();

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(new MockMultipartFile("file", "校园卡.png", "image/png", pngBytes()))
                        .header("Authorization", bearer(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.url", matchesPattern("/uploads/[0-9a-f\\-]{36}\\.png")))
                .andExpect(jsonPath("$.data.originalName").value("校园卡.png"));

        assertThat(fileCount()).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("2. 非图片后缀：400/40001，不落盘")
    void rejectNonImageExtension() throws Exception {
        long before = fileCount();

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(new MockMultipartFile("file", "readme.txt", "text/plain", "hello".getBytes()))
                        .header("Authorization", bearer(student)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        assertThat(fileCount()).isEqualTo(before);
    }

    @Test
    @DisplayName("3. 后缀与内容不一致（png 后缀 + jpg 内容）：400/40001")
    void rejectContentMismatch() throws Exception {
        byte[] fakePng = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x00, 0x00, 0x00, 0x00};

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(new MockMultipartFile("file", "fake.png", "image/png", fakePng))
                        .header("Authorization", bearer(student)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value("文件后缀与图片内容不一致"));
    }

    @Test
    @DisplayName("4. 超过 2MB：400/10008")
    void rejectOversizedImage() throws Exception {
        byte[] big = new byte[2 * 1024 * 1024 + 1];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;
        big[2] = (byte) 0xFF;

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(new MockMultipartFile("file", "big.jpg", "image/jpeg", big))
                        .header("Authorization", bearer(student)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10008));
    }

    @Test
    @DisplayName("5. 未登录：401/40101")
    void anonymousCannotUpload() throws Exception {
        mockMvc.perform(multipart("/api/uploads/image")
                        .file(new MockMultipartFile("file", "campus.png", "image/png", pngBytes())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    @DisplayName("6. 管理员没有 upload:image：403/40301（管理员不参与交易）")
    void adminCannotUpload() throws Exception {
        mockMvc.perform(multipart("/api/uploads/image")
                        .file(new MockMultipartFile("file", "campus.png", "image/png", pngBytes()))
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    // ---------- 辅助方法 ----------

    private byte[] pngBytes() {
        byte[] rest = new byte[32];
        byte[] data = new byte[PNG_MAGIC.length + rest.length];
        System.arraycopy(PNG_MAGIC, 0, data, 0, PNG_MAGIC.length);
        return data;
    }

    private long fileCount() throws IOException {
        Path dir = Paths.get(uploadDir);
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream.count();
        }
    }

    private AppUser newUser(String studentNo, String nickname, String role, String hash) {
        AppUser user = new AppUser();
        user.setStudentNo(studentNo);
        user.setNickname(nickname);
        user.setPasswordHash(hash);
        user.setRole(role);
        user.setStatus("ACTIVE");
        user.setVerifiedAt(LocalDateTime.now());
        return user;
    }

    private String bearer(AppUser user) {
        return "Bearer " + jwtService.issue(user).token();
    }
}
