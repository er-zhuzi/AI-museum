package com.museum.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class Visitor {
    private Long id;
    private String phone;
    private String name;
    private String avatarUrl;
    private Integer points;
    private LocalDate signDate;
    @TableField("is_manager")
    private Boolean manager;
    private String inviteCode;
    private Long usedById;
    private LocalDateTime usedAt;
    private LocalDateTime createdAt;
}
