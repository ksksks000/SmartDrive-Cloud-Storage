package com.wangpan.dto.files;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class InitUploadResponse {

    private String uploadId;
    private boolean instant;
    private Long fileId;
    private long chunkSize;
    private List<Integer> uploadedChunks;
}

