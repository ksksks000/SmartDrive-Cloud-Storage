package com.wangpan.controller;

import com.wangpan.common.BizException;
import com.wangpan.common.ErrorCode;
import com.wangpan.common.Result;
import com.wangpan.dto.files.InitUploadRequest;
import com.wangpan.dto.files.InitUploadResponse;
import com.wangpan.dto.files.MergeRequest;
import com.wangpan.dto.files.MergeResponse;
import com.wangpan.security.TenantContext;
import com.wangpan.service.FileUploadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files/upload")
@RequiredArgsConstructor
public class UploadController {

    private final FileUploadService uploadService;

    @PostMapping(value = "/direct", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Long> direct(
            @RequestPart("file") MultipartFile file,
            @RequestParam("parentDirId") long parentDirId,
            @RequestParam("fileName") String fileName,
            @RequestParam(value = "md5", required = false) String md5) {
        TenantContext.CurrentUser current = requireCurrent();
        return Result.success(uploadService.directUpload(
                current.getTenantId(), current.getUserId(), parentDirId, fileName, md5, file));
    }

    @PostMapping("/init")
    public Result<InitUploadResponse> init(@Valid @RequestBody InitUploadRequest request) {
        TenantContext.CurrentUser current = requireCurrent();
        String md5 = request.getMd5() == null ? null : request.getMd5().toLowerCase();
        return Result.success(uploadService.initUpload(current.getTenantId(), current.getUserId(),
                request.getParentDirId(), request.getFileName(), request.getSize(), md5));
    }

    @PostMapping(value = "/chunk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> chunk(
            @RequestParam("uploadId") String uploadId,
            @RequestParam("index") int index,
            @RequestPart("chunk") MultipartFile chunk) {
        Long tenantId = requireTenant();
        uploadService.chunkUpload(tenantId, uploadId, index, chunk);
        return Result.success();
    }

    @PostMapping("/merge")
    public Result<MergeResponse> merge(@Valid @RequestBody MergeRequest request) {
        Long tenantId = requireTenant();
        return Result.success(new MergeResponse(uploadService.mergeUpload(tenantId, request.getUploadId())));
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "未选择租户");
        }
        return tenantId;
    }

    private TenantContext.CurrentUser requireCurrent() {
        TenantContext.CurrentUser current = TenantContext.get();
        if (current == null || current.getTenantId() == null) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "未选择租户");
        }
        return current;
    }
}

