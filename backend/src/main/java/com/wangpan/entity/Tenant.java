package com.wangpan.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tenant")
public class Tenant {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private Long ownerUserId;
    private Long capacityUsed;
    private Long capacityTotal;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

