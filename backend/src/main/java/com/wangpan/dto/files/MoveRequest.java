package com.wangpan.dto.files;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MoveRequest {

    @NotNull(message = "id不能为空")
    private Long id;

    @NotNull(message = "targetParentId不能为空")
    private Long targetParentId;
}

