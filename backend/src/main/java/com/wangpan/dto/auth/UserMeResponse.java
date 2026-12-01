package com.wangpan.dto.auth;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserMeResponse {

    private Long userId;
    private String username;
    private String nickname;
    private String email;
    private boolean admin;
    private Long tenantId;
    private String tenantName;
    private String role;
    private Long capacityUsed;
    private Long capacityTotal;
}

