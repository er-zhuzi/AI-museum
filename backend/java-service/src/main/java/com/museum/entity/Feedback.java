package com.museum.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Feedback {
    private Long id;
    private String type;
    private String content;
    private String contact;
    private LocalDateTime createdAt;
}
