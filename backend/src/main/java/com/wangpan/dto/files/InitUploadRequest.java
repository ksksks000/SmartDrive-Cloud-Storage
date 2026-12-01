package com.wangpan.dto.files;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class InitUploadRequest {

    @NotNull(message = "parentDirId不能为空")
    private Long parentDirId;

    @NotBlank(message = "fileName不能为空")
    private String fileName;

    @NotNull(message = "size不能为空")
    @Min(value = 1, message = "文件大小必须大于0")
    private Long size;

    @Pattern(regexp = "^[a-f0-9]{32}$", message = "md5格式不正确")
    private String md5;
}

