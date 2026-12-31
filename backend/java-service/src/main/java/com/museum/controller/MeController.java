package com.museum.controller;

import com.museum.auth.Auth;
import com.museum.auth.AuthUser;
import com.museum.auth.Role;
import com.museum.common.BizException;
import com.museum.common.Texts;
import com.museum.entity.Visitor;
import com.museum.mapper.VisitorMapper;
import com.museum.service.UploadService;
import com.museum.service.VisitorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 接口 15–20：个人中心与积分 */
@Auth(Role.VISITOR)
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final VisitorService visitorService;
    private final VisitorMapper visitorMapper;
    private final UploadService uploadService;

    record Profile(String avatarUrl, String name, String maskedPhone, int points, boolean isManager,
                   boolean signedToday, String inviteCode, boolean inviteUsed) {
    }

    record NameRequest(String name) {
    }

    record Name(String name) {
    }

    record Avatar(String avatarUrl) {
    }

    record Points(int points) {
    }

    record RedeemRequest(String code) {
    }

    record RechargeRequest(@NotNull(message = "请选择充值金额") BigDecimal amount,
                           @NotNull(message = "请选择支付方式") @Pattern(regexp = "微信支付", message = "仅支持微信支付") String channel) {
    }

    @GetMapping
    public Profile profile(AuthUser user) {
        Visitor v = visitorService.get(user.id());
        return new Profile(v.getAvatarUrl(), v.getName(), Texts.maskPhone(v.getPhone()), v.getPoints(), v.getManager(),
                LocalDate.now().equals(v.getSignDate()), v.getInviteCode(), v.getUsedById() != null);
    }

    @PutMapping("/name")
    public Name rename(@RequestBody NameRequest request, AuthUser user) {
        String name = request.name() == null ? "" : request.name().strip();
        if (name.isEmpty() || Texts.length(name) > 12) throw BizException.badRequest("BAD_PARAM", "用户名为 1 至 12 个字");
        Visitor change = changeOf(user);
        change.setName(name);
        visitorMapper.updateById(change);
        return new Name(name);
    }

    @PostMapping("/avatar")
    public Avatar avatar(@RequestPart("file") MultipartFile file, AuthUser user) {
        String previous = visitorService.get(user.id()).getAvatarUrl();
        Visitor change = changeOf(user);
        change.setAvatarUrl(uploadService.save(file, "avatars"));
        visitorMapper.updateById(change);
        uploadService.deleteUnused(previous);
        return new Avatar(change.getAvatarUrl());
    }

    // 只带要改的字段，避免用旧值覆盖并发变化的积分
    private Visitor changeOf(AuthUser user) {
        Visitor change = new Visitor();
        change.setId(user.id());
        return change;
    }

    @PostMapping("/sign-in")
    public Points signIn(AuthUser user) {
        return new Points(visitorService.signIn(user.id()));
    }

    @PostMapping("/invite/redeem")
    public Points redeem(@RequestBody RedeemRequest request, AuthUser user) {
        return new Points(visitorService.redeem(user.id(), request.code()));
    }

    // 演示环境不真实扣款，正式接入时应在支付回调确认后再加积分
    @PostMapping("/points/recharge")
    public Points recharge(@Valid @RequestBody RechargeRequest request, AuthUser user) {
        return new Points(visitorService.buyPoints(user.id(), request.amount()));
    }
}
