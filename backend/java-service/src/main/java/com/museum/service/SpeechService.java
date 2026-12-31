package com.museum.service;

import com.museum.common.BizException;
import com.museum.config.MuseumProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** 讲解词逐句合成语音。同一句话用同一个音色只合成一次，之后直接读缓存文件 */
@Service
@RequiredArgsConstructor
public class SpeechService {

    // 分句规则要和前端 ExplainView.vue 一致，两边靠句子序号对应
    private static final Pattern SENTENCE_BREAK =
            Pattern.compile("(?<=[。！？])|(?<=[.!?]\\s)", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern READABLE = Pattern.compile("[\\p{L}\\p{N}]");

    private final MuseumProperties properties;
    private final AiService ai;
    // 几个人同时请求同一句时只合成一次
    private final Object[] locks = Stream.generate(Object::new).limit(16).toArray();

    /** 返回讲解词第 index 句（从 0 开始）的 mp3 文件，style 决定音色 */
    public Path sentence(String guide, String style, int index) {
        String[] sentences = SENTENCE_BREAK.split(guide);
        if (index < 0 || index >= sentences.length || !READABLE.matcher(sentences[index]).find()) {
            throw BizException.notFound("没有这一句");
        }
        String text = sentences[index].strip();
        String voice = properties.speech().voices().get(style);
        String name = sha256(voice + "\n" + text) + ".mp3";
        Path file = Path.of(properties.speech().cacheDir(), name).toAbsolutePath();
        if (Files.exists(file)) return file;
        synchronized (locks[Math.floorMod(name.hashCode(), locks.length)]) {
            if (!Files.exists(file)) save(file, ai.speech(text, voice));
        }
        return file;
    }

    // 先写临时文件再改名，读缓存时拿到的一定是完整的音频
    private static void save(Path file, byte[] audio) {
        try {
            Files.createDirectories(file.getParent());
            Path temporary = Files.createTempFile(file.getParent(), "speech", ".tmp");
            Files.write(temporary, audio);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
