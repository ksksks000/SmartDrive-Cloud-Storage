package com.wangpan.dto.shares;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ShareVO {
    private Long id;
    private Long fileId;
    private String fileName;
    private String shareCode;
    private String extractCode;
    private LocalDateTime expireAt;
    private LocalDateTime createdAt;
    private String status;
}
