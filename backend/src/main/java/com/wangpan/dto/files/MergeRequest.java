package com.wangpan.dto.files;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MergeRequest {

    @NotBlank(message = "uploadId不能为空")
    private String uploadId;
}

