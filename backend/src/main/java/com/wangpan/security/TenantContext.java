package com.wangpan.security;

import lombok.AllArgsConstructor;
import lombok.Data;

public final class TenantContext {

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private TenantContext() {
    }

    @Data
    @AllArgsConstructor
    public static class CurrentUser {
        private Long userId;
        private Long tenantId;
        private boolean admin;
        private String username;
    }

    public static void set(Long userId, Long tenantId, boolean admin, String username) {
        HOLDER.set(new CurrentUser(userId, tenantId, admin, username));
    }

    public static CurrentUser get() {
        return HOLDER.get();
    }

    public static Long getUserId() {
        CurrentUser user = HOLDER.get();
        return user == null ? null : user.getUserId();
    }

    public static Long getTenantId() {
        CurrentUser user = HOLDER.get();
        return user == null ? null : user.getTenantId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}

