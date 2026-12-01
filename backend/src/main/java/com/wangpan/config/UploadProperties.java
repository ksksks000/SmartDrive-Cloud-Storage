package com.wangpan.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "wangpan.upload")
public class UploadProperties {

    private String baseDir = "./data/files";
    private long smallFileThresholdBytes = 50L * 1024 * 1024;
    private long chunkSizeBytes = 5L * 1024 * 1024;
    private long maxFileSizeBytes = 5L * 1024 * 1024 * 1024;
}

