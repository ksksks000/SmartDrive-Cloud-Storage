package com.wangpan.controller;

import com.wangpan.common.Result;
import com.wangpan.common.TenantGuard;
import com.wangpan.dto.shares.CreateShareRequest;
import com.wangpan.dto.shares.CreateShareResponse;
import com.wangpan.dto.shares.ShareVO;
import com.wangpan.service.ShareService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/shares")
@RequiredArgsConstructor
public class ShareController {

    private final ShareService shareService;

    @PostMapping
    public Result<CreateShareResponse> create(@Valid @RequestBody CreateShareRequest request) {
        var current = TenantGuard.requireCurrentUser();
        return Result.success(shareService.create(current.getTenantId(), current.getUserId(), request));
    }

    @GetMapping
    public Result<List<ShareVO>> list() {
        var current = TenantGuard.requireCurrentUser();
        return Result.success(shareService.list(current.getTenantId(), current.getUserId()));
    }

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        var current = TenantGuard.requireCurrentUser();
        shareService.cancel(current.getTenantId(), current.getUserId(), id);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        var current = TenantGuard.requireCurrentUser();
        shareService.delete(current.getTenantId(), current.getUserId(), id);
        return Result.success();
    }

    @DeleteMapping("/removed")
    public Result<Integer> clearRemoved() {
        var current = TenantGuard.requireCurrentUser();
        return Result.success(shareService.clearRemoved(current.getTenantId(), current.getUserId()));
    }
}
