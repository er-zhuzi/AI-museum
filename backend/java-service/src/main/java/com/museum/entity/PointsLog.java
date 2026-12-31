package com.museum.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PointsLog {
    private Long id;
    private Long visitorId;
    private Integer delta;
    private String reason;
    private Integer balanceAfter;
    private LocalDateTime createdAt;
}
