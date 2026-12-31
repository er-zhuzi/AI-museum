package com.museum.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class Bill {
    private Long id;
    private LocalDateTime occurredAt;
    private String type;
    private String detail;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
}
