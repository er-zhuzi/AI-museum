package com.museum.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.museum.common.BizException;
import com.museum.common.Texts;
import com.museum.config.MuseumProperties;
import com.museum.mapper.VisitorMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import static com.museum.service.PointsService.QUESTION_COST;

/** 调用 Python AI 服务；积分和钱包的校验、扣费都在这里完成 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiService {

    private static final int MAX_HISTORY = 20;
    private static final String CHAT_FAILED = "AI 暂时无法回答，本次不扣积分";

    private final VisitorMapper visitorMapper;
    private final PointsService pointsService;
    private final WalletService walletService;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final MuseumProperties properties;

    // uvicorn 只支持 HTTP/1.1
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public record Message(String role, String text) {
    }

    public SseEmitter chat(long visitorId, String input, List<Message> history) {
        String question = input == null ? "" : input.strip();
        if (question.isEmpty()) throw BizException.badRequest("BAD_PARAM", "请输入问题");
        if (Texts.length(question) > 200) throw BizException.badRequest("BAD_PARAM", "问题不超过 200 字");
        if (visitorMapper.points(visitorId) < QUESTION_COST) {
            throw BizException.badRequest("POINTS_NOT_ENOUGH", "积分不足，每次提问需要 " + QUESTION_COST + " 积分");
        }
        // 同一游客同时只能有一个提问进行中
        String lock = "museum:ai-lock:" + visitorId;
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lock, "1", Duration.ofMinutes(5)))) {
            throw BizException.badRequest("QUESTION_IN_PROGRESS", "上一个问题还在回答中");
        }

        List<Message> recent = history == null ? List.of() : history.stream()
                .filter(m -> m != null && m.text() != null && !m.text().isBlank())
                .map(m -> new Message(Objects.toString(m.role(), "user"), m.text()))
                .toList();
        recent = recent.subList(Math.max(0, recent.size() - MAX_HISTORY), recent.size());

        SseEmitter emitter = new SseEmitter(Duration.ofMinutes(3).toMillis());
        Map<String, Object> body = Map.of("question", question, "history", recent);
        executor.submit(() -> relay(visitorId, body, emitter, lock));
        return emitter;
    }

    private void relay(long visitorId, Map<String, Object> body, SseEmitter emitter, String lock) {
        try {
            HttpResponse<Stream<String>> response = http.send(post("/chat", body), HttpResponse.BodyHandlers.ofLines());
            boolean finished = false;
            try (Stream<String> lines = response.body()) {
                if (response.statusCode() != 200) throw new IOException("AI 服务返回 " + response.statusCode());
                String event = "";
                for (String line : (Iterable<String>) lines::iterator) {
                    if (line.startsWith("event: ")) {
                        event = line.substring(7);
                    } else if (line.startsWith("data: ")) {
                        String data = line.substring(6);
                        if (event.equals("delta")) {
                            send(emitter, "delta", data);
                        } else if (event.equals("done")) {
                            // 回答完整生成后才扣费
                            pointsService.change(visitorId, -QUESTION_COST, "AI 提问");
                            finished = true;
                            send(emitter, "done", Map.of("points", visitorMapper.points(visitorId)));
                        } else if (event.equals("error")) {
                            finished = true;
                            send(emitter, "error", data);
                        }
                    }
                }
            }
            if (!finished) send(emitter, "error", Map.of("message", CHAT_FAILED));
        } catch (ClientGone e) {
            log.info("游客 {} 中途断开，本次不扣积分", visitorId);
        } catch (Exception e) {
            log.warn("AI 回答失败", e);
            try {
                send(emitter, "error", Map.of("message", CHAT_FAILED));
            } catch (ClientGone ignored) {
                // 客户端已经不在了
            }
        } finally {
            redis.delete(lock);
            emitter.complete();
        }
    }

    private static class ClientGone extends RuntimeException {
    }

    private void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            throw new ClientGone();
        }
    }

    /** 生成少儿或英语讲解，成功后才从钱包扣费 */
    public String guide(String name, String guideNormal, String style) {
        BigDecimal price = properties.prices().generate();
        if (walletService.balance().compareTo(price) < 0) {
            throw BizException.badRequest("BALANCE_NOT_ENOUGH", "余额不足，请先到钱包充值");
        }
        String guide;
        try {
            Map<String, Object> body = Map.of("name", name, "guideNormal", guideNormal, "style", style);
            HttpResponse<String> response = http.send(post("/guide", body), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IOException("AI 服务返回 " + response.statusCode() + " " + response.body());
            guide = objectMapper.readTree(response.body()).path("guide").asText();
        } catch (IOException | InterruptedException e) {
            log.warn("生成讲解失败", e);
            throw new BizException(HttpStatus.BAD_GATEWAY, "AI_FAILED", "生成失败，本次不扣费");
        }
        String label = style.equals("kids") ? "少儿讲解" : "英语讲解";
        if (!walletService.spend("生成讲解", name.strip() + " · " + label, price)) {
            throw BizException.badRequest("BALANCE_NOT_ENOUGH", "余额不足，请先到钱包充值");
        }
        return guide;
    }

    /** 把一句讲解词合成为 mp3 */
    public byte[] speech(String text, String voice) {
        try {
            Map<String, Object> body = Map.of("text", text, "voice", voice);
            HttpResponse<byte[]> response = http.send(post("/speech", body), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) throw new IOException("AI 服务返回 " + response.statusCode());
            return response.body();
        } catch (IOException | InterruptedException e) {
            log.warn("语音合成失败", e);
            throw new BizException(HttpStatus.BAD_GATEWAY, "TTS_FAILED", "语音生成失败，请稍后再试");
        }
    }

    private HttpRequest post(String path, Object body) throws IOException {
        return HttpRequest.newBuilder(URI.create(properties.aiBaseUrl() + path))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(objectMapper.writeValueAsBytes(body)))
                .build();
    }
}
