package com.museum.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.museum.auth.Auth;
import com.museum.auth.Role;
import com.museum.common.BizException;
import com.museum.common.Items;
import com.museum.common.Texts;
import com.museum.entity.News;
import com.museum.mapper.NewsMapper;
import com.museum.service.UploadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** 接口 13、14、32–34：宣传内容 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class NewsController {

    private final NewsMapper newsMapper;
    private final UploadService uploadService;

    record NewsItem(Long id, String title, String summary, LocalDate publishedDate, String coverImageUrl) {
    }

    record NewsDetail(String title, LocalDate publishedDate, String coverImageUrl, List<String> content) {
    }

    record NewsRequest(@NotBlank(message = "请填写标题") @Size(max = 40, message = "标题不超过 40 字") String title,
                       @NotBlank(message = "请填写摘要") @Size(max = 60, message = "摘要不超过 60 字") String summary,
                       @NotBlank(message = "请填写正文") @Size(max = 10000, message = "正文过长") String content,
                       @NotBlank(message = "请上传封面图片") @Size(max = 255, message = "图片地址过长") String coverImageUrl) {
    }

    record Created(Long id) {
    }

    @GetMapping("/news")
    public Items<NewsItem> list(@RequestParam(defaultValue = "") String keyword) {
        var query = Wrappers.<News>lambdaQuery();
        if (!keyword.isBlank()) {
            String escaped = Texts.escapeLike(keyword);
            query.and(q -> q.like(News::getTitle, escaped).or().like(News::getSummary, escaped));
        }
        query.orderByDesc(News::getPublishedDate).orderByDesc(News::getId);
        return new Items<>(newsMapper.selectList(query).stream()
                .map(n -> new NewsItem(n.getId(), n.getTitle(), n.getSummary(), n.getPublishedDate(), n.getCoverImageUrl()))
                .toList());
    }

    @GetMapping("/news/{id}")
    public NewsDetail detail(@PathVariable long id) {
        News news = require(id);
        return new NewsDetail(news.getTitle(), news.getPublishedDate(), news.getCoverImageUrl(),
                news.getContent().lines().toList());
    }

    @Auth(Role.ADMIN)
    @PostMapping("/admin/news")
    public Created create(@Valid @RequestBody NewsRequest request) {
        News news = new News();
        fill(news, request);
        news.setPublishedDate(LocalDate.now());
        news.setCreatedAt(LocalDateTime.now());
        newsMapper.insert(news);
        return new Created(news.getId());
    }

    @Auth(Role.ADMIN)
    @PutMapping("/admin/news/{id}")
    public void update(@PathVariable long id, @Valid @RequestBody NewsRequest request) {
        News news = require(id);
        String previous = news.getCoverImageUrl();
        fill(news, request);
        newsMapper.updateById(news);
        uploadService.deleteUnused(previous);
    }

    @Auth(Role.ADMIN)
    @DeleteMapping("/admin/news/{id}")
    public void delete(@PathVariable long id) {
        News news = newsMapper.selectById(id);
        if (newsMapper.deleteById(id) == 0) throw BizException.notFound("内容不存在");
        uploadService.deleteUnused(news.getCoverImageUrl());
    }

    private News require(long id) {
        News news = newsMapper.selectById(id);
        if (news == null) throw BizException.notFound("内容不存在");
        return news;
    }

    private void fill(News news, NewsRequest request) {
        news.setTitle(request.title().strip());
        news.setSummary(request.summary().strip());
        // 一段一行，去掉空行
        news.setContent(request.content().lines().map(String::strip).filter(line -> !line.isEmpty())
                .collect(Collectors.joining("\n")));
        news.setCoverImageUrl(request.coverImageUrl());
    }
}
