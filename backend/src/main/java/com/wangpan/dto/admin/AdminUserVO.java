package com.wangpan.dto.admin;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AdminUserVO {
    private Long id;
    private String username;
    private String email;
    private String nickname;
    private Integer status;
    private Boolean admin;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
