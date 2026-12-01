package com.wangpan.dto.shares;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CreateShareResponse {
    private String shareCode;
    private String shareUrl;
    private String extractCode;
}
