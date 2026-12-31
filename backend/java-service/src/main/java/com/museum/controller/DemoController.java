package com.museum.controller;

import com.museum.auth.Auth;
import com.museum.auth.Role;
import com.museum.service.DemoDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 接口 45：仅用于课程演示，正式环境应删除 */
@RestController
@RequiredArgsConstructor
public class DemoController {

    private final DemoDataService demoDataService;

    @Auth(Role.ADMIN)
    @PostMapping("/api/admin/demo/reset")
    public void reset() {
        demoDataService.reset();
    }
}
