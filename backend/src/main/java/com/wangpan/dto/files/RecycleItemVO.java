package com.wangpan.dto.files;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class RecycleItemVO {

    private Long id;
    private String name;
    private Integer type;
    private Long size;
    private String mimeType;
    private Long originalParentId;
    private String originalParentName;
    private LocalDateTime deletedAt;
    private Long remainingDays;
}
