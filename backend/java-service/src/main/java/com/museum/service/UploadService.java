package com.museum.service;

import com.museum.common.BizException;
import com.museum.config.MuseumProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class UploadService {

    // 数据库里保存图片地址的所有字段
    private static final String IMAGE_URLS = """
            SELECT avatar_url AS url FROM visitor
            UNION ALL SELECT image_url FROM exhibit
            UNION ALL SELECT cover_image_url FROM news""";

    private final MuseumProperties properties;
    private final JdbcTemplate jdbc;

    /** 保存图片，返回访问地址 */
    public String save(MultipartFile file, String folder) {
        try {
            String name = UUID.randomUUID() + "." + imageType(file);
            Path directory = Path.of(properties.uploadDir(), folder).toAbsolutePath();
            Files.createDirectories(directory);
            file.transferTo(directory.resolve(name));
            return "/uploads/" + folder + "/" + name;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 数据库里正在使用的上传图片 */
    public List<String> inUse() {
        return jdbc.queryForList("SELECT url FROM (" + IMAGE_URLS + ") t WHERE url LIKE '/uploads/%'", String.class);
    }

    /** 删掉没有任何记录在用的上传图片；演示自带图片等其他地址不处理。要在记录改完、删完之后调用 */
    public void deleteUnused(String url) {
        if (url == null || !url.startsWith("/uploads/")) return;
        try {
            Path root = Path.of(properties.uploadDir()).toAbsolutePath().normalize();
            Path file = root.resolve(url.substring("/uploads/".length())).normalize();
            // 图片地址是接口传进来的，只删上传目录里的文件
            if (!file.startsWith(root) || !Files.isRegularFile(file)) return;
            String sql = "SELECT COUNT(*) FROM (" + IMAGE_URLS + ") t WHERE url = ?";
            if (jdbc.queryForObject(sql, Integer.class, url) > 0) return;
            Files.delete(file);
            log.info("删除不再使用的图片：{}", url);
        } catch (IOException | InvalidPathException e) {
            log.warn("删除旧图片失败：{}", url, e);
        }
    }

    // 管理端一选好图就上传，没保存的话不会有记录引用它。留一天，避免删掉还开着、没来得及保存的表单里的图
    @Scheduled(initialDelay = 10, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
    public void deleteAbandoned() {
        long deadline = Instant.now().minus(Duration.ofDays(1)).toEpochMilli();
        for (String folder : List.of("avatars", "images")) {
            Path directory = Path.of(properties.uploadDir(), folder);
            if (!Files.isDirectory(directory)) continue;
            try (Stream<Path> files = Files.list(directory)) {
                files.filter(file -> file.toFile().lastModified() < deadline)
                        .forEach(file -> deleteUnused("/uploads/" + folder + "/" + file.getFileName()));
            } catch (IOException e) {
                log.warn("清理上传目录失败：{}", directory, e);
            }
        }
    }

    // 按文件头判断类型，不相信扩展名
    private String imageType(MultipartFile file) throws IOException {
        byte[] head;
        try (InputStream input = file.getInputStream()) {
            head = input.readNBytes(12);
        }
        String text = new String(head, StandardCharsets.ISO_8859_1);
        if (text.startsWith("\u00ff\u00d8\u00ff")) return "jpg";
        if (text.startsWith("\u0089PNG")) return "png";
        if (text.startsWith("RIFF") && text.endsWith("WEBP")) return "webp";
        throw BizException.badRequest("BAD_FILE", "只支持 jpg、png、webp 图片");
    }
}
