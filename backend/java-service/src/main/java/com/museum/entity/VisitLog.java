package com.museum.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class VisitLog {
    private Long id;
    private String hallId;
    private Long visitorId;
    private LocalDateTime visitedAt;
}
