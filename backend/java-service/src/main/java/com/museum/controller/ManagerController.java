package com.museum.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.museum.auth.Auth;
import com.museum.auth.Role;
import com.museum.common.BizException;
import com.museum.common.Items;
import com.museum.common.Texts;
import com.museum.entity.Visitor;
import com.museum.mapper.VisitorMapper;
import com.museum.service.VisitorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 接口 42–44：游客端管理者 */
@Auth(Role.ADMIN)
@RestController
@RequestMapping("/api/admin/managers")
@RequiredArgsConstructor
public class ManagerController {

    private final VisitorMapper visitorMapper;
    private final VisitorService visitorService;

    record Manager(Long visitorId, String name, String maskedPhone) {
    }

    record AddRequest(@NotNull(message = "请输入手机号") @Pattern(regexp = "1\\d{10}", message = "请输入正确的手机号") String phone) {
    }

    @GetMapping
    public Items<Manager> list() {
        var query = Wrappers.<Visitor>lambdaQuery().eq(Visitor::getManager, true).orderByAsc(Visitor::getId);
        return new Items<>(visitorMapper.selectList(query).stream()
                .map(v -> new Manager(v.getId(), v.getName(), Texts.maskPhone(v.getPhone())))
                .toList());
    }

    @PostMapping
    public void add(@Valid @RequestBody AddRequest request) {
        Visitor visitor = visitorService.findByPhone(request.phone());
        if (visitor == null) throw BizException.badRequest("NOT_REGISTERED", "该手机号未注册");
        if (visitor.getManager()) throw BizException.badRequest("ALREADY_MANAGER", "该游客已是管理者");
        setManager(visitor.getId(), true);
    }

    @DeleteMapping("/{visitorId}")
    public void remove(@PathVariable long visitorId) {
        if (visitorService.get(visitorId) == null) throw BizException.notFound("游客不存在");
        setManager(visitorId, false);
    }

    private void setManager(long visitorId, boolean manager) {
        Visitor change = new Visitor();
        change.setId(visitorId);
        change.setManager(manager);
        visitorMapper.updateById(change);
    }
}
