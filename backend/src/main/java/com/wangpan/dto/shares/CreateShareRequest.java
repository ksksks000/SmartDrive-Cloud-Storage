package com.wangpan.dto.shares;

import lombok.Data;

@Data
public class CreateShareRequest {
    private Long fileId;
    private Integer expireDays;
    private String extractCode;
}
