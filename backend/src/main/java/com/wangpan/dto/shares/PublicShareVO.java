package com.wangpan.dto.shares;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class PublicShareVO {
    private String fileName;
    private Long size;
    private String mimeType;
    private boolean extractRequired;
    private LocalDateTime expireAt;
    private String status;
}
