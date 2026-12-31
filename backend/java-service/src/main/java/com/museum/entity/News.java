package com.museum.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class News {
    private Long id;
    private String title;
    private String summary;
    private String content;
    private String coverImageUrl;
    private LocalDate publishedDate;
    private LocalDateTime createdAt;
}
