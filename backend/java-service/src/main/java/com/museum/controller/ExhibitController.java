package com.museum.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.museum.auth.AuthUser;
import com.museum.auth.Role;
import com.museum.common.BizException;
import com.museum.common.Items;
import com.museum.common.Texts;
import com.museum.entity.Exhibit;
import com.museum.entity.Hall;
import com.museum.entity.VisitLog;
import com.museum.mapper.ExhibitMapper;
import com.museum.mapper.HallMapper;
import com.museum.mapper.VisitLogMapper;
import com.museum.service.SpeechService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

/** 接口 5–8、47：游客端展厅与藏品 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ExhibitController {

    private final HallMapper hallMapper;
    private final ExhibitMapper exhibitMapper;
    private final VisitLogMapper visitLogMapper;
    private final SpeechService speechService;

    record HallItem(String id, String name, String coverUrl) {
    }

    record HallInfo(String id, String name, long count) {
    }

    record ExhibitCard(String id, String name, String imageUrl) {
    }

    record HallExhibits(HallInfo hall, List<ExhibitCard> items) {
    }

    record Detail(String id, String name, String imageUrl, String hallId, String hallName,
                  String guideNormal, String guideKids, String guideEn) {
    }

    @GetMapping("/halls")
    public Items<HallItem> halls() {
        List<Hall> halls = hallMapper.selectList(Wrappers.<Hall>lambdaQuery().orderByAsc(Hall::getSortOrder));
        return new Items<>(halls.stream().map(hall -> {
            // 封面藏品被删除后为 null，由前端显示默认图
            Exhibit cover = hall.getCoverExhibitId() == null ? null : exhibitMapper.selectById(hall.getCoverExhibitId());
            return new HallItem(hall.getId(), hall.getName(), cover == null ? null : cover.getImageUrl());
        }).toList());
    }

    @GetMapping("/halls/{hallId}/exhibits")
    public HallExhibits hallExhibits(@PathVariable String hallId, @RequestParam(defaultValue = "") String keyword) {
        Hall hall = hallMapper.selectById(hallId);
        if (hall == null) throw BizException.notFound("展厅不存在");
        long count = exhibitMapper.selectCount(Wrappers.<Exhibit>lambdaQuery().eq(Exhibit::getHallId, hallId));
        List<ExhibitCard> items = exhibitMapper.selectList(Wrappers.<Exhibit>lambdaQuery()
                        .eq(Exhibit::getHallId, hallId)
                        .like(!keyword.isBlank(), Exhibit::getName, Texts.escapeLike(keyword))
                        .orderByDesc(Exhibit::getCreatedAt))
                .stream()
                .map(e -> new ExhibitCard(e.getId(), e.getName(), e.getImageUrl()))
                .toList();
        return new HallExhibits(new HallInfo(hall.getId(), hall.getName(), count), items);
    }

    @GetMapping("/exhibits")
    public Items<ExhibitMapper.ExhibitRow> search(@RequestParam(defaultValue = "") String keyword) {
        return new Items<>(exhibitMapper.search(Texts.like(keyword)));
    }

    /** 只有游客点藏品进入或扫码时带 visit=1 才记点击量 */
    @GetMapping("/exhibits/{id}")
    public Detail detail(@PathVariable String id, @RequestParam(defaultValue = "false") boolean visit, AuthUser user) {
        Exhibit exhibit = exhibitMapper.selectById(id);
        if (exhibit == null) throw BizException.notFound("藏品不存在");
        Hall hall = hallMapper.selectById(exhibit.getHallId());
        if (visit && (user == null || user.role() == Role.VISITOR)) {
            VisitLog log = new VisitLog();
            log.setHallId(hall.getId());
            log.setVisitorId(user == null ? null : user.id());
            log.setVisitedAt(LocalDateTime.now());
            visitLogMapper.insert(log);
        }
        return new Detail(exhibit.getId(), exhibit.getName(), exhibit.getImageUrl(), hall.getId(), hall.getName(),
                exhibit.getGuideNormal(), exhibit.getGuideKids(), exhibit.getGuideEn());
    }

    /** 讲解词某一句的语音。按句取，页面才能高亮正在读的那句 */
    @GetMapping("/exhibits/{id}/speech/{style}/{index}")
    public ResponseEntity<Resource> speech(@PathVariable String id, @PathVariable String style, @PathVariable int index) {
        Exhibit exhibit = exhibitMapper.selectById(id);
        if (exhibit == null) throw BizException.notFound("藏品不存在");
        String guide = switch (style) {
            case "normal" -> exhibit.getGuideNormal();
            case "kids" -> exhibit.getGuideKids();
            case "en" -> exhibit.getGuideEn();
            default -> throw BizException.badRequest("BAD_PARAM", "请求参数错误");
        };
        Path audio = speechService.sentence(guide, style, index);
        // 讲解词改过后，同一个地址对应的语音也变了，所以让浏览器每次凭 ETag 确认
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("audio/mpeg"))
                .cacheControl(CacheControl.noCache())
                .eTag(audio.getFileName().toString())
                .body(new FileSystemResource(audio));
    }
}
