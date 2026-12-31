package com.museum.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class Wallet {
    @TableId(type = IdType.INPUT)
    private Integer id;
    private BigDecimal balance;
    private LocalDateTime updatedAt;
}
