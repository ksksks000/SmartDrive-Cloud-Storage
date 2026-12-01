package com.wangpan.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wangpan.common.AdminGuard;
import com.wangpan.common.Result;
import com.wangpan.common.TenantGuard;
import com.wangpan.dto.admin.AdminTenantVO;
import com.wangpan.dto.admin.AdminUserVO;
import com.wangpan.dto.admin.UpdateTenantQuotaRequest;
import com.wangpan.dto.admin.UpdateUserStatusRequest;
import com.wangpan.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/users")
    public Result<Page<AdminUserVO>> listUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        AdminGuard.requireAdmin();
        return Result.success(adminService.listUsers(keyword, page, Math.min(size, 100)));
    }

    @PutMapping("/users/{id}/status")
    public Result<Void> updateUserStatus(@PathVariable Long id, @RequestBody UpdateUserStatusRequest request) {
        AdminGuard.requireAdmin();
        var current = TenantGuard.requireCurrentUser();
        adminService.updateUserStatus(current.getUserId(), id, request.getStatus());
        return Result.success();
    }

    @GetMapping("/tenants")
    public Result<Page<AdminTenantVO>> listTenants(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        AdminGuard.requireAdmin();
        return Result.success(adminService.listTenants(page, Math.min(size, 100)));
    }

    @PutMapping("/tenants/{id}/quota")
    public Result<Void> updateTenantQuota(@PathVariable Long id, @RequestBody UpdateTenantQuotaRequest request) {
        AdminGuard.requireAdmin();
        adminService.updateTenantQuota(id, request.getCapacityTotal());
        return Result.success();
    }
}
