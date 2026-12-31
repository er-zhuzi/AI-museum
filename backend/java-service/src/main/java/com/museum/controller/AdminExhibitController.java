package com.museum.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.museum.auth.Auth;
import com.museum.auth.Role;
import com.museum.common.BizException;
import com.museum.common.PageResult;
import com.museum.common.Texts;
import com.museum.entity.Exhibit;
import com.museum.mapper.ExhibitMapper;
import com.museum.mapper.HallMapper;
import com.museum.service.UploadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

/** 接口 26–29、31：展品管理与图片上传 */
@Auth(Role.ADMIN)
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminExhibitController {

    private static final String NOT_BLANK = "(?s).*\\S.*";

    private final ExhibitMapper exhibitMapper;
    private final HallMapper hallMapper;
    private final UploadService uploadService;

    record CreateRequest(@NotBlank(message = "请填写展品名称") @Size(max = 30, message = "展品名称不超过 30 字") String name,
                         @NotBlank(message = "请选择所属展厅") String hallId,
                         @NotBlank(message = "请填写普通讲解") @Size(max = 5000, message = "讲解过长") String guideNormal,
                         @NotBlank(message = "请填写少儿讲解") @Size(max = 5000, message = "讲解过长") String guideKids,
                         @NotBlank(message = "请填写英语讲解") @Size(max = 5000, message = "讲解过长") String guideEn,
                         @NotBlank(message = "请上传展品图片") @Size(max = 255, message = "图片地址过长") String imageUrl) {
    }

    /** 只更新提交的字段；提交了就不能为空 */
    record UpdateRequest(@Pattern(regexp = NOT_BLANK, message = "展品名称不能为空") @Size(max = 30, message = "展品名称不超过 30 字") String name,
                         String hallId,
                         @Pattern(regexp = NOT_BLANK, message = "普通讲解不能为空") @Size(max = 5000, message = "讲解过长") String guideNormal,
                         @Pattern(regexp = NOT_BLANK, message = "少儿讲解不能为空") @Size(max = 5000, message = "讲解过长") String guideKids,
                         @Pattern(regexp = NOT_BLANK, message = "英语讲解不能为空") @Size(max = 5000, message = "讲解过长") String guideEn,
                         @Pattern(regexp = NOT_BLANK, message = "展品图片不能为空") @Size(max = 255, message = "图片地址过长") String imageUrl) {
    }

    record Created(String id) {
    }

    record Uploaded(String url) {
    }

    @GetMapping("/exhibits")
    public PageResult<ExhibitMapper.ExhibitRow> list(@RequestParam(defaultValue = "") String keyword,
                                                     @RequestParam(defaultValue = "all") String hallId,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "12") int pageSize) {
        IPage<ExhibitMapper.ExhibitRow> result = exhibitMapper.adminPage(
                new Page<>(Math.max(page, 1), Math.clamp(pageSize, 1, 100)),
                keyword.isBlank() ? null : Texts.like(keyword),
                hallId.isBlank() || hallId.equals("all") ? null : hallId);
        return new PageResult<>(result.getTotal(), result.getRecords());
    }

    @PostMapping("/exhibits")
    public Created create(@Valid @RequestBody CreateRequest request) {
        requireHall(request.hallId());
        Exhibit exhibit = new Exhibit();
        exhibit.setId("x" + Long.toString(System.currentTimeMillis(), 36)
                + Integer.toString(ThreadLocalRandom.current().nextInt(36 * 36 * 36), 36));
        exhibit.setName(request.name().strip());
        exhibit.setHallId(request.hallId());
        exhibit.setGuideNormal(request.guideNormal());
        exhibit.setGuideKids(request.guideKids());
        exhibit.setGuideEn(request.guideEn());
        exhibit.setImageUrl(request.imageUrl());
        exhibit.setCreatedAt(LocalDateTime.now());
        exhibit.setUpdatedAt(exhibit.getCreatedAt());
        exhibitMapper.insert(exhibit);
        return new Created(exhibit.getId());
    }

    @PutMapping("/exhibits/{id}")
    public void update(@PathVariable String id, @Valid @RequestBody UpdateRequest request) {
        Exhibit previous = exhibitMapper.selectById(id);
        if (previous == null) throw BizException.notFound("藏品不存在");
        if (request.hallId() != null) requireHall(request.hallId());
        // updateById 跳过 null 字段
        Exhibit change = new Exhibit();
        change.setId(id);
        change.setName(request.name() == null ? null : request.name().strip());
        change.setHallId(request.hallId());
        change.setGuideNormal(request.guideNormal());
        change.setGuideKids(request.guideKids());
        change.setGuideEn(request.guideEn());
        change.setImageUrl(request.imageUrl());
        change.setUpdatedAt(LocalDateTime.now());
        exhibitMapper.updateById(change);
        uploadService.deleteUnused(previous.getImageUrl());
    }

    /** 评论随外键级联删除，展厅封面引用自动置空 */
    @DeleteMapping("/exhibits/{id}")
    public void delete(@PathVariable String id) {
        Exhibit exhibit = exhibitMapper.selectById(id);
        if (exhibitMapper.deleteById(id) == 0) throw BizException.notFound("藏品不存在");
        uploadService.deleteUnused(exhibit.getImageUrl());
    }

    @PostMapping("/uploads")
    public Uploaded upload(@RequestPart("file") MultipartFile file) {
        return new Uploaded(uploadService.save(file, "images"));
    }

    private void requireHall(String hallId) {
        if (hallMapper.selectById(hallId) == null) throw BizException.badRequest("BAD_PARAM", "展厅不存在");
    }
}
