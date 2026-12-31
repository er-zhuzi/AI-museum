package com.museum.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Exhibit {
    @TableId(type = IdType.INPUT)
    private String id;
    private String hallId;
    private String name;
    private String guideNormal;
    private String guideKids;
    private String guideEn;
    private String imageUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
