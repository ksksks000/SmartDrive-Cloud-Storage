package com.wangpan.common;

import com.wangpan.security.TenantContext;

public final class TenantGuard {

    private TenantGuard() {
    }

    public static long requireTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "未选择租户");
        }
        return tenantId;
    }

    public static TenantContext.CurrentUser requireCurrentUser() {
        TenantContext.CurrentUser current = TenantContext.get();
        if (current == null || current.getTenantId() == null) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "未选择租户");
        }
        return current;
    }
}
