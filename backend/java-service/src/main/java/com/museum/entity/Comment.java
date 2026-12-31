package com.museum.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Comment {
    private Long id;
    private String exhibitId;
    private Long visitorId;
    private String content;
    private LocalDateTime createdAt;
}
