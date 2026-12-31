package com.museum.controller;

import com.museum.auth.Auth;
import com.museum.auth.AuthUser;
import com.museum.auth.Role;
import com.museum.common.BizException;
import com.museum.common.Items;
import com.museum.common.Texts;
import com.museum.entity.Comment;
import com.museum.mapper.CommentMapper;
import com.museum.mapper.CommentMapper.CommentRow;
import com.museum.mapper.ExhibitMapper;
import com.museum.mapper.VisitorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 接口 9–11、21、35：评论 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommentController {

    private final CommentMapper commentMapper;
    private final ExhibitMapper exhibitMapper;
    private final VisitorMapper visitorMapper;

    record CommentRequest(String content) {
    }

    /** mine 供前端判断能否长按删除 */
    record CommentItem(Long id, String userName, String content, LocalDateTime createdAt, boolean mine) {
    }

    record CommentList(int total, List<CommentItem> items) {
    }

    record MyComment(Long id, String exhibitId, String exhibitName, String content, LocalDateTime createdAt) {
    }

    record AdminComment(Long id, String exhibitName, String exhibitImageUrl, String userName, String content,
                        LocalDateTime createdAt) {
    }

    @GetMapping("/exhibits/{id}/comments")
    public CommentList list(@PathVariable String id, AuthUser user) {
        List<CommentItem> items = commentMapper.list(id, null, null).stream()
                .map(row -> new CommentItem(row.getId(), row.getUserName(), row.getContent(), row.getCreatedAt(),
                        user != null && user.role() == Role.VISITOR && Objects.equals(row.getVisitorId(), user.id())))
                .toList();
        return new CommentList(items.size(), items);
    }

    @Auth(Role.VISITOR)
    @PostMapping("/exhibits/{id}/comments")
    public CommentItem post(@PathVariable String id, @RequestBody CommentRequest request, AuthUser user) {
        String content = request.content() == null ? "" : request.content().strip();
        if (content.isEmpty()) throw BizException.badRequest("BAD_PARAM", "请输入评论内容");
        if (Texts.length(content) > 200) throw BizException.badRequest("BAD_PARAM", "评论不超过 200 字");
        if (exhibitMapper.selectById(id) == null) throw BizException.notFound("藏品不存在");

        Comment comment = new Comment();
        comment.setExhibitId(id);
        comment.setVisitorId(user.id());
        comment.setContent(content);
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);
        return new CommentItem(comment.getId(), visitorMapper.selectById(user.id()).getName(), content,
                comment.getCreatedAt(), true);
    }

    @Auth({Role.VISITOR, Role.ADMIN})
    @DeleteMapping("/comments/{id}")
    public void delete(@PathVariable long id, AuthUser user) {
        Comment comment = commentMapper.selectById(id);
        if (comment == null) throw BizException.notFound("评论不存在");
        boolean allowed = user.role() == Role.ADMIN
                || Objects.equals(comment.getVisitorId(), user.id())
                || visitorMapper.selectById(user.id()).getManager();
        if (!allowed) throw new BizException(HttpStatus.FORBIDDEN, "FORBIDDEN", "只能删除自己的评论");
        commentMapper.deleteById(id);
    }

    @Auth(Role.VISITOR)
    @GetMapping("/me/comments")
    public Items<MyComment> mine(AuthUser user) {
        return new Items<>(commentMapper.list(null, user.id(), null).stream()
                .map(row -> new MyComment(row.getId(), row.getExhibitId(), row.getExhibitName(), row.getContent(),
                        row.getCreatedAt()))
                .toList());
    }

    @Auth(Role.ADMIN)
    @GetMapping("/admin/comments")
    public Items<AdminComment> all(@RequestParam(defaultValue = "") String keyword) {
        List<CommentRow> rows = commentMapper.list(null, null, keyword.isBlank() ? null : Texts.like(keyword));
        return new Items<>(rows.stream()
                .map(row -> new AdminComment(row.getId(), Objects.requireNonNullElse(row.getExhibitName(), "已删除的展品"),
                        row.getExhibitImageUrl(), row.getUserName(), row.getContent(), row.getCreatedAt()))
                .toList());
    }
}
