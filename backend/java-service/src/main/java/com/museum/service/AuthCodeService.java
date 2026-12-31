package com.museum.service;

import com.museum.common.BizException;
import com.museum.config.MuseumProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 短信验证码，存在 Redis 里。配了阿里云密钥时发真短信，否则用固定的演示验证码 */
@Service
@RequiredArgsConstructor
public class AuthCodeService {

    private static final Duration LIFETIME = Duration.ofMinutes(5);
    private static final int MAX_ATTEMPTS = 5;

    private final StringRedisTemplate redis;
    private final MuseumProperties properties;
    private final SmsService smsService;
    private final SecureRandom random = new SecureRandom();

    /** 返回演示验证码，供前端自动填入；发了真短信时返回 null */
    public String send(String phone, String ip) {
        String cooldown = "museum:code-cooldown:" + phone;
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(cooldown, "1", Duration.ofSeconds(60)))) {
            throw BizException.badRequest("TOO_FREQUENT", "验证码已发送，请 60 秒后再试");
        }
        if (!smsService.enabled()) {
            String code = properties.sms().demoCode();
            save(phone, code);
            return code;
        }
        String code = "%06d".formatted(random.nextInt(1_000_000));
        try {
            sendWithinLimits(phone, ip, code);
        } catch (RuntimeException e) {
            // 没发出去，不用等 60 秒
            redis.delete(cooldown);
            throw e;
        }
        save(phone, code);
        return null;
    }

    /** 验证码只能用一次，输错 5 次作废 */
    public void verify(String phone, String code) {
        String key = "museum:code:" + phone;
        String expected = redis.opsForValue().get(key);
        if (expected != null) {
            // 先计数再比对，并发猜测也超不过次数上限
            if (redis.opsForValue().increment("museum:code-attempts:" + phone) > MAX_ATTEMPTS) {
                throw BizException.badRequest("BAD_CODE", "输错次数太多，请重新获取验证码");
            }
            if (code.equals(expected) && Boolean.TRUE.equals(redis.delete(key))) return;
        }
        throw BizException.badRequest("BAD_CODE", "验证码错误或已过期");
    }

    private void save(String phone, String code) {
        redis.opsForValue().set("museum:code:" + phone, code, LIFETIME);
        redis.opsForValue().set("museum:code-attempts:" + phone, "0", LIFETIME);
    }

    // 先占次数再发送，并发请求也超不过上限；没发出去就退还
    private void sendWithinLimits(String phone, String ip, String code) {
        MuseumProperties.Sms limits = properties.sms();
        LocalDateTime now = LocalDateTime.now();
        String today = "museum:sms-count:" + now.toLocalDate();
        List<String> counted = new ArrayList<>();
        try {
            count(counted, today + ":phone:" + phone, limits.phoneDailyLimit(), "该手机号今天的验证码次数已用完，请明天再试");
            count(counted, today + ":ip:" + ip + ":" + now.getHour(), limits.ipHourlyLimit(), "获取验证码太频繁，请稍后再试");
            count(counted, today + ":all", limits.dailyLimit(), "今天的验证码已发完，请明天再试");
            smsService.send(phone, code);
        } catch (RuntimeException e) {
            counted.forEach(redis.opsForValue()::decrement);
            throw e;
        }
    }

    private void count(List<String> counted, String key, int limit, String message) {
        long used = redis.opsForValue().increment(key);
        redis.expire(key, Duration.ofDays(1));
        counted.add(key);
        if (used > limit) throw BizException.badRequest("SMS_LIMIT", message);
    }
}
