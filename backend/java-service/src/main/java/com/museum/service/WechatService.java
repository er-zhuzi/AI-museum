package com.museum.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.museum.common.BizException;
import com.museum.config.MuseumProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

/** 网页在微信里调起扫一扫所需的签名（JS-SDK 权限验证） */
@Slf4j
@Service
@RequiredArgsConstructor
public class WechatService {

    private static final String API = "https://api.weixin.qq.com/cgi-bin/";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final MuseumProperties properties;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public record Signature(String appId, long timestamp, String nonceStr, String signature) {
    }

    public Signature sign(String url) {
        MuseumProperties.Wechat wechat = properties.wechat();
        if (wechat.appId().isBlank() || wechat.appSecret().isBlank()) throw failed("未配置微信账号，暂时无法扫码");
        long timestamp = Instant.now().getEpochSecond();
        String nonceStr = UUID.randomUUID().toString().replace("-", "");
        // 参数按名称的字典序拼接，顺序不能改
        String text = "jsapi_ticket=" + ticket(wechat) + "&noncestr=" + nonceStr + "&timestamp=" + timestamp + "&url=" + url;
        return new Signature(wechat.appId(), timestamp, nonceStr, sha1(text));
    }

    /** jsapi_ticket 有效期 2 小时，微信限制获取次数，所以缓存在 Redis */
    private synchronized String ticket(MuseumProperties.Wechat wechat) {
        String key = "museum:wechat-ticket:" + wechat.appId();
        String cached = redis.opsForValue().get(key);
        if (cached != null) return cached;
        String token = get("token?grant_type=client_credential&appid=" + wechat.appId() + "&secret=" + wechat.appSecret())
                .path("access_token").asText();
        JsonNode result = get("ticket/getticket?type=jsapi&access_token=" + token);
        String ticket = result.path("ticket").asText();
        redis.opsForValue().set(key, ticket, Duration.ofSeconds(result.path("expires_in").asLong() - 300));
        return ticket;
    }

    // 请求地址里带密钥，不要写进日志
    private JsonNode get(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(API + path)).timeout(Duration.ofSeconds(10)).build();
            JsonNode body = objectMapper.readTree(http.send(request, HttpResponse.BodyHandlers.ofString()).body());
            if (body.path("errcode").asInt() != 0) {
                throw new IOException("微信返回 " + body.path("errcode").asInt() + " " + body.path("errmsg").asText());
            }
            return body;
        } catch (IOException | InterruptedException e) {
            log.warn("获取微信签名凭证失败", e);
            throw failed("微信扫码暂时不可用");
        }
    }

    private static BizException failed(String message) {
        return new BizException(HttpStatus.BAD_GATEWAY, "WECHAT_FAILED", message);
    }

    private static String sha1(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
