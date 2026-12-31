package com.museum.controller;

import com.museum.service.WechatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 接口 46：微信扫一扫签名 */
@RestController
@RequestMapping("/api/wechat")
@RequiredArgsConstructor
public class WechatController {

    private final WechatService wechatService;

    @GetMapping("/signature")
    public WechatService.Signature signature(@RequestParam String url) {
        return wechatService.sign(url);
    }
}
