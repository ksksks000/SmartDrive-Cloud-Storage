package com.wangpan.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wangpan.common.Result;
import com.wangpan.common.TenantGuard;
import com.wangpan.dto.files.RecycleItemVO;
import com.wangpan.service.RecycleService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/files/recycle")
@RequiredArgsConstructor
public class RecycleController {

    private final RecycleService recycleService;

    @GetMapping
    public Result<Page<RecycleItemVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        long tenantId = TenantGuard.requireTenantId();
        return Result.success(recycleService.list(tenantId, keyword, page, Math.min(size, 100)));
    }

    @PostMapping("/{id}/restore")
    public Result<RecycleService.RecycleRestoreResult> restore(@PathVariable Long id) {
        long tenantId = TenantGuard.requireTenantId();
        return Result.success(recycleService.restore(tenantId, id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> purge(@PathVariable Long id) {
        long tenantId = TenantGuard.requireTenantId();
        recycleService.purge(tenantId, id);
        return Result.success();
    }

    @DeleteMapping("/clear")
    public Result<Integer> clear() {
        long tenantId = TenantGuard.requireTenantId();
        return Result.success(recycleService.clear(tenantId));
    }
}
