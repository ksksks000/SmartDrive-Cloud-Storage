package com.wangpan.dto.admin;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AdminTenantVO {
    private Long id;
    private String name;
    private Long ownerUserId;
    private String ownerName;
    private Long capacityUsed;
    private Long capacityTotal;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
