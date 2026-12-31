package com.museum.service;

import com.aliyun.dypnsapi20170525.Client;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeResponseBody;
import com.aliyun.tea.TeaException;
import com.aliyun.teaopenapi.models.Config;
import com.museum.common.BizException;
import com.museum.config.MuseumProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import static com.museum.common.Texts.maskPhone;

/** 通过阿里云“短信认证服务”发验证码短信 */
@Slf4j
@Service
public class SmsService {

    private final MuseumProperties.Sms config;
    /** 没配密钥时为 null，即演示模式 */
    private final Client client;

    public SmsService(MuseumProperties properties) throws Exception {
        config = properties.sms();
        if (config.accessKeyId().isBlank() || config.accessKeySecret().isBlank()) {
            client = null;
            log.info("短信验证码：演示模式，固定为 {}，不发短信", config.demoCode());
        } else {
            Config aliyun = new Config()
                    .setAccessKeyId(config.accessKeyId())
                    .setAccessKeySecret(config.accessKeySecret());
            aliyun.endpoint = "dypnsapi.aliyuncs.com";
            client = new Client(aliyun);
            log.info("短信验证码：发真实短信，签名“{}”", config.signName());
        }
    }

    public boolean enabled() {
        return client != null;
    }

    public void send(String phone, String code) {
        // min 是短信里写的有效分钟数
        SendSmsVerifyCodeRequest request = new SendSmsVerifyCodeRequest()
                .setPhoneNumber(phone)
                .setSignName(config.signName())
                .setTemplateCode(config.templateCode())
                .setTemplateParam("{\"code\":\"" + code + "\",\"min\":\"5\"}");
        String error;
        try {
            SendSmsVerifyCodeResponseBody body = client.sendSmsVerifyCode(request).getBody();
            if ("OK".equals(body.getCode())) return;
            error = body.getCode() + " " + body.getMessage();
        } catch (TeaException e) {
            // 阿里云用 HTTP 400 返回的错误，错误码不在 message 里
            error = e.getCode() + " " + e.getMessage();
        } catch (Exception e) {
            error = e.getMessage();
        }
        // 余额不足、密钥或签名不对等原因只写日志，不告诉游客
        log.warn("短信发送失败（{}）：{}", maskPhone(phone), error);
        throw new BizException(HttpStatus.BAD_GATEWAY, "SMS_FAILED", explain(String.valueOf(error)));
    }

    private static String explain(String error) {
        if (error.contains("MOBILE_NUMBER_ILLEGAL")) return "请输入正确的手机号";
        if (error.contains("BUSINESS_LIMIT_CONTROL")) return "该手机号今天收到的验证码太多了，请明天再试";
        // 阿里云的限频错误码有 FREQUENCY_FAIL 和 biz.FREQUENCY 两种
        if (error.contains("FREQUENCY")) return "发送太频繁，请稍后再试";
        return "短信发送失败，请稍后再试";
    }
}
