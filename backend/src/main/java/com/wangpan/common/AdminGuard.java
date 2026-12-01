package com.wangpan.common;

import com.wangpan.security.TenantContext;

public final class AdminGuard {

    private AdminGuard() {
    }

    public static void requireAdmin() {
        TenantContext.CurrentUser current = TenantContext.get();
        if (current == null || !current.isAdmin()) {
            throw BizException.of(ErrorCode.FORBIDDEN, "需要管理员权限");
        }
    }
}
