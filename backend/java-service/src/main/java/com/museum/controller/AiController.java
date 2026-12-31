package com.museum.controller;

import com.museum.auth.Auth;
import com.museum.auth.AuthUser;
import com.museum.auth.Role;
import com.museum.service.AiService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/** 接口 12、30：AI 功能 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    record ChatRequest(String question, List<AiService.Message> history) {
    }

    record GuideRequest(@NotBlank(message = "请填写展品名称") @Size(max = 30, message = "展品名称不超过 30 字") String name,
                        @NotBlank(message = "请填写普通讲解") @Size(max = 5000, message = "普通讲解过长") String guideNormal,
                        @NotNull(message = "请指定讲解类型") @Pattern(regexp = "kids|en", message = "讲解类型只能是 kids 或 en") String style) {
    }

    record GuideResult(String guide) {
    }

    @Auth(Role.VISITOR)
    @PostMapping("/ai/chat")
    public SseEmitter chat(@RequestBody ChatRequest request, AuthUser user) {
        return aiService.chat(user.id(), request.question(), request.history());
    }

    @Auth(Role.ADMIN)
    @PostMapping("/admin/exhibits/ai-guides")
    public GuideResult guide(@Valid @RequestBody GuideRequest request) {
        return new GuideResult(aiService.guide(request.name(), request.guideNormal(), request.style()));
    }
}
