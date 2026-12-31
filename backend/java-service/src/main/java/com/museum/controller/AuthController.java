package com.museum.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.museum.auth.Auth;
import com.museum.auth.AuthUser;
import com.museum.auth.Role;
import com.museum.auth.TokenService;
import com.museum.common.BizException;
import com.museum.entity.Admin;
import com.museum.entity.Visitor;
import com.museum.mapper.AdminMapper;
import com.museum.service.AuthCodeService;
import com.museum.service.VisitorService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 接口 1–4：认证与登录 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final AuthCodeService authCodeService;
    private final VisitorService visitorService;
    private final AdminMapper adminMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    record PhoneRequest(@NotNull(message = "请输入手机号") @Pattern(regexp = "1\\d{10}", message = "请输入正确的手机号") String phone) {
    }

    record LoginRequest(@NotNull(message = "请输入手机号") @Pattern(regexp = "1\\d{10}", message = "请输入正确的手机号") String phone,
                        @NotBlank(message = "请输入验证码") String code) {
    }

    /** demoCode 只在演示模式下有值 */
    record SendCodeResult(String demoCode) {
    }

    record LoginResult(String token, String name, int points, boolean isManager, boolean registered) {
    }

    record AdminLoginRequest(@NotBlank(message = "请输入用户名") String username,
                             @NotBlank(message = "请输入密码") String password) {
    }

    record AdminLoginResult(String token, String username) {
    }

    record PasswordRequest(@NotBlank(message = "请输入原密码") String oldPassword,
                           @NotNull(message = "请输入新密码") @Size(min = 6, max = 64, message = "新密码不少于 6 位") String newPassword) {
    }

    @PostMapping("/auth/send-code")
    public SendCodeResult sendCode(@Valid @RequestBody PhoneRequest request, HttpServletRequest http) {
        return new SendCodeResult(authCodeService.send(request.phone(), http.getRemoteAddr()));
    }

    @PostMapping("/auth/login")
    public LoginResult login(@Valid @RequestBody LoginRequest request) {
        authCodeService.verify(request.phone(), request.code());
        VisitorService.Login login = visitorService.loginOrRegister(request.phone());
        Visitor visitor = login.visitor();
        String token = tokenService.issue(Role.VISITOR, visitor.getId());
        return new LoginResult(token, visitor.getName(), visitor.getPoints(), visitor.getManager(), login.registered());
    }

    @PostMapping("/admin/login")
    public AdminLoginResult adminLogin(@Valid @RequestBody AdminLoginRequest request) {
        Admin admin = adminMapper.selectOne(Wrappers.<Admin>lambdaQuery().eq(Admin::getUsername, request.username()));
        if (admin == null || !passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
            throw BizException.badRequest("LOGIN_FAILED", "用户名或密码错误");
        }
        return new AdminLoginResult(tokenService.issue(Role.ADMIN, admin.getId()), admin.getUsername());
    }

    @Auth(Role.ADMIN)
    @PutMapping("/admin/password")
    public void changePassword(@Valid @RequestBody PasswordRequest request, AuthUser user) {
        Admin admin = adminMapper.selectById(user.id());
        if (!passwordEncoder.matches(request.oldPassword(), admin.getPasswordHash())) {
            throw BizException.badRequest("WRONG_PASSWORD", "原密码错误");
        }
        admin.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        adminMapper.updateById(admin);
    }
}
