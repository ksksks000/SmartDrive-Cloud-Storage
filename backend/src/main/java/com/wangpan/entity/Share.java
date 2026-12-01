package com.wangpan.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("share")
public class Share {

    public static final int STATUS_ACTIVE = 1;
    public static final int STATUS_CANCELLED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long sharerId;
    private Long fileId;
    private String shareCode;
    private String extractCode;
    private LocalDateTime expireAt;
    private Integer status;
    private LocalDateTime createdAt;
}
