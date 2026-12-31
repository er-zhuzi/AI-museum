package com.museum.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

@Data
public class Hall {
    @TableId(type = IdType.INPUT)
    private String id;
    private String name;
    private String coverExhibitId;
    private Integer sortOrder;
}
