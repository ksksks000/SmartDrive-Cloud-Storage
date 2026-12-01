package com.wangpan.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("file")
public class FileEntity {

    public static final int TYPE_DIRECTORY = 1;
    public static final int TYPE_FILE = 2;
    public static final int STATUS_NORMAL = 1;
    public static final int STATUS_RECYCLED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long uploaderId;
    private Long parentId;
    private String name;
    private Integer type;
    private Long size;
    private String storagePath;
    private String md5;
    private String mimeType;
    private Integer status;
    private LocalDateTime deletedAt;
    private Long originalParentId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

