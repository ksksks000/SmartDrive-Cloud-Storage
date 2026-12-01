package com.wangpan.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wangpan.common.Result;
import com.wangpan.common.TenantGuard;
import com.wangpan.dto.files.BreadcrumbItemVO;
import com.wangpan.dto.files.FileItemVO;
import com.wangpan.dto.files.MkdirRequest;
import com.wangpan.dto.files.MoveRequest;
import com.wangpan.dto.files.RenameRequest;
import com.wangpan.entity.FileEntity;
import com.wangpan.service.FileService;
import com.wangpan.storage.StorageService;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;
    private final StorageService storage;

    @GetMapping
    public Result<Page<FileItemVO>> list(
            @RequestParam(defaultValue = "0") long parentId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        long tenantId = TenantGuard.requireTenantId();
        return Result.success(fileService.list(tenantId, parentId, page, Math.min(size, 100)));
    }

    @GetMapping("/search")
    public Result<Page<FileItemVO>> search(
            @RequestParam String keyword,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        long tenantId = TenantGuard.requireTenantId();
        return Result.success(fileService.search(tenantId, keyword, type, page, Math.min(size, 100)));
    }

    @GetMapping("/breadcrumb")
    public Result<List<BreadcrumbItemVO>> breadcrumb(@RequestParam(defaultValue = "0") long dirId) {
        long tenantId = TenantGuard.requireTenantId();
        return Result.success(fileService.breadcrumb(tenantId, dirId));
    }

    @PostMapping("/mkdir")
    public Result<Long> mkdir(@Valid @RequestBody MkdirRequest request) {
        var current = TenantGuard.requireCurrentUser();
        return Result.success(fileService.mkdir(current.getTenantId(), current.getUserId(), request));
    }

    @PostMapping("/rename")
    public Result<Void> rename(@Valid @RequestBody RenameRequest request) {
        long tenantId = TenantGuard.requireTenantId();
        fileService.rename(tenantId, request);
        return Result.success();
    }

    @PostMapping("/move")
    public Result<Void> move(@Valid @RequestBody MoveRequest request) {
        long tenantId = TenantGuard.requireTenantId();
        fileService.move(tenantId, request);
        return Result.success();
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long id) {
        long tenantId = TenantGuard.requireTenantId();
        FileEntity file = fileService.getDownloadable(tenantId, id);
        String encodedName = URLEncoder.encode(file.getName(), StandardCharsets.UTF_8).replace("+", "%20");
        String asciiName = file.getName().replaceAll("[^\\x20-\\x7e]", "_");
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(file.getMimeType());
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + asciiName + "\"; filename*=UTF-8''" + encodedName)
                .contentLength(file.getSize())
                .body(new InputStreamResource(storage.open(file.getStoragePath())));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        long tenantId = TenantGuard.requireTenantId();
        fileService.softDelete(tenantId, id);
        return Result.success();
    }

}

