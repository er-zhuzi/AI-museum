package com.museum.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.Map;

@ConfigurationProperties("museum")
public record MuseumProperties(String jwtSecret, int tokenDays, String uploadDir, String aiBaseUrl, Speech speech,
                               Sms sms, Wechat wechat, Prices prices) {

    /** voices 按讲解风格（normal、kids、en）指定音色 */
    public record Speech(String cacheDir, Map<String, String> voices) {
    }

    /** 没配密钥时不发短信，验证码固定为 demoCode。三个 limit 是发真短信时的条数上限 */
    public record Sms(String accessKeyId, String accessKeySecret, String signName, String templateCode, String demoCode,
                      int phoneDailyLimit, int ipHourlyLimit, int dailyLimit) {
    }

    public record Wechat(String appId, String appSecret) {
    }

    public record Prices(BigDecimal register, BigDecimal invite, BigDecimal signIn, BigDecimal generate) {
    }
}
