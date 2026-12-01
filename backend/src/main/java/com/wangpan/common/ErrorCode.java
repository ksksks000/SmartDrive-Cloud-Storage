package com.wangpan.common;

public final class ErrorCode {

    private ErrorCode() {
    }

    public static final int BAD_REQUEST = 40001;
    public static final int UNAUTHORIZED = 40101;
    public static final int FORBIDDEN = 40301;
    public static final int NOT_FOUND = 40401;
    public static final int CONFLICT = 40901;
    public static final int FILE_TOO_LARGE = 41301;
    public static final int QUOTA_EXCEEDED = 41302;
    public static final int TYPE_FORBIDDEN = 41501;
}

