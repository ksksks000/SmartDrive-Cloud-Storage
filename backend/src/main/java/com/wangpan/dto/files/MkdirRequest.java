package com.wangpan.dto.files;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MkdirRequest {

    @NotNull(message = "parentId不能为空")
    private Long parentId;

    @NotBlank(message = "目录名不能为空")
    private String name;
}

