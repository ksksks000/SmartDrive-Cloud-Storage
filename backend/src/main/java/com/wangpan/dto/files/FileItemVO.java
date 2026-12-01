package com.wangpan.dto.files;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class FileItemVO {

    private Long id;
    private Long parentId;
    private String name;
    private Integer type;
    private Long size;
    private String mimeType;
    private LocalDateTime updatedAt;
}

