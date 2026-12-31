package com.museum.auth;

import com.museum.common.BizException;
import com.museum.mapper.AdminMapper;
import com.museum.mapper.VisitorMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTRIBUTE = "authUser";

    private final TokenService tokenService;
    private final VisitorMapper visitorMapper;
    private final AdminMapper adminMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 流式接口结束时会再进来一次，首次进入时已经校验过
        if (request.getDispatcherType() == DispatcherType.ASYNC || !(handler instanceof HandlerMethod method)) return true;

        AuthUser user = resolve(request.getHeader("Authorization"));
        request.setAttribute(ATTRIBUTE, user);

        Auth auth = method.getMethodAnnotation(Auth.class);
        if (auth == null) auth = method.getBeanType().getAnnotation(Auth.class);
        if (auth == null) return true;
        if (user == null) throw new BizException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录");
        if (!Arrays.asList(auth.value()).contains(user.role())) {
            throw new BizException(HttpStatus.FORBIDDEN, "FORBIDDEN", "没有权限");
        }
        return true;
    }

    private AuthUser resolve(String header) {
        if (header == null || !header.startsWith("Bearer ")) return null;
        AuthUser user = tokenService.parse(header.substring(7));
        if (user == null) return null;
        // 重置演示数据后，旧令牌对应的账号可能已经不存在
        Object account = user.role() == Role.ADMIN ? adminMapper.selectById(user.id()) : visitorMapper.selectById(user.id());
        return account == null ? null : user;
    }
}
