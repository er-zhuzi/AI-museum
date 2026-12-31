package com.museum.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.museum.auth.Auth;
import com.museum.auth.Role;
import com.museum.common.Items;
import com.museum.entity.Feedback;
import com.museum.mapper.FeedbackMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/** 接口 22、36：反馈 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackMapper feedbackMapper;

    record FeedbackRequest(@NotNull(message = "请选择反馈类型") @Pattern(regexp = "建议|问题|其他", message = "请选择反馈类型") String type,
                           @NotBlank(message = "请填写反馈内容") @Size(max = 300, message = "反馈不超过 300 字") String content,
                           @Size(max = 50, message = "联系方式过长") String contact) {
    }

    record FeedbackItem(Long id, String type, String content, String contact, LocalDateTime createdAt) {
    }

    @PostMapping("/feedback")
    public void submit(@Valid @RequestBody FeedbackRequest request) {
        Feedback feedback = new Feedback();
        feedback.setType(request.type());
        feedback.setContent(request.content().strip());
        feedback.setContact(request.contact() == null || request.contact().isBlank() ? null : request.contact());
        feedback.setCreatedAt(LocalDateTime.now());
        feedbackMapper.insert(feedback);
    }

    @Auth(Role.ADMIN)
    @GetMapping("/admin/feedback")
    public Items<FeedbackItem> list() {
        var query = Wrappers.<Feedback>lambdaQuery().orderByDesc(Feedback::getCreatedAt).orderByDesc(Feedback::getId);
        return new Items<>(feedbackMapper.selectList(query).stream()
                .map(f -> new FeedbackItem(f.getId(), f.getType(), f.getContent(), f.getContact(), f.getCreatedAt()))
                .toList());
    }
}
