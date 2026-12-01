-- 网盘系统建表脚本（MySQL 8）
-- 字符集统一 utf8mb4

CREATE DATABASE IF NOT EXISTS `wangpan` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `wangpan`;

CREATE TABLE IF NOT EXISTS `sys_user` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`      VARCHAR(64)  NOT NULL COMMENT '用户名',
  `email`         VARCHAR(128) NOT NULL COMMENT '邮箱',
  `password_hash` VARCHAR(100) NOT NULL COMMENT '密码哈希(BCrypt)',
  `nickname`      VARCHAR(64)  NULL COMMENT '昵称',
  `avatar`        VARCHAR(255) NULL COMMENT '头像URL',
  `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1正常 0禁用',
  `is_admin`      TINYINT      NOT NULL DEFAULT 0 COMMENT '平台管理员: 1是 0否',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_email` (`email`)
) ENGINE=InnoDB COMMENT='用户表';

CREATE TABLE IF NOT EXISTS `tenant` (
  `id`             BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`           VARCHAR(64) NOT NULL COMMENT '租户名称',
  `owner_user_id`  BIGINT   NOT NULL COMMENT '所有者用户ID',
  `capacity_used`  BIGINT   NOT NULL DEFAULT 0 COMMENT '已用容量(字节)',
  `capacity_total` BIGINT   NOT NULL DEFAULT 0 COMMENT '总容量(字节)',
  `status`         TINYINT  NOT NULL DEFAULT 1 COMMENT '状态: 1正常 0禁用',
  `created_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_owner` (`owner_user_id`)
) ENGINE=InnoDB COMMENT='租户(团队空间)表';

CREATE TABLE IF NOT EXISTS `tenant_member` (
  `id`        BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` BIGINT      NOT NULL COMMENT '租户ID',
  `user_id`   BIGINT      NOT NULL COMMENT '用户ID',
  `role`      VARCHAR(16) NOT NULL DEFAULT 'MEMBER' COMMENT '角色: OWNER/ADMIN/MEMBER',
  `joined_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_user` (`tenant_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB COMMENT='租户成员表';

CREATE TABLE IF NOT EXISTS `file` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id`          BIGINT       NOT NULL COMMENT '所属租户',
  `uploader_id`        BIGINT       NOT NULL COMMENT '上传者用户ID',
  `parent_id`          BIGINT       NOT NULL DEFAULT 0 COMMENT '父目录ID, 0为根',
  `name`               VARCHAR(255) NOT NULL COMMENT '名称',
  `type`               TINYINT      NOT NULL COMMENT '类型: 1目录 2文件',
  `size`               BIGINT       NOT NULL DEFAULT 0 COMMENT '大小(字节), 目录恒为0',
  `storage_path`       VARCHAR(512) NULL COMMENT '物理存储相对路径, 目录为空',
  `md5`                VARCHAR(32)  NULL COMMENT '文件MD5',
  `mime_type`          VARCHAR(128) NULL COMMENT 'MIME类型',
  `status`             TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1正常 2回收站 3彻底删除',
  `deleted_at`         DATETIME     NULL COMMENT '进入回收站时间',
  `original_parent_id` BIGINT       NULL COMMENT '删除前父目录ID',
  `created_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tenant_parent` (`tenant_id`, `parent_id`, `status`),
  KEY `idx_tenant_md5` (`tenant_id`, `md5`)
) ENGINE=InnoDB COMMENT='文件与目录统一表';

CREATE TABLE IF NOT EXISTS `share` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id`    BIGINT      NOT NULL COMMENT '所属租户',
  `sharer_id`    BIGINT      NOT NULL COMMENT '分享者用户ID',
  `file_id`      BIGINT      NOT NULL COMMENT '分享的文件/目录ID',
  `share_code`   VARCHAR(32) NOT NULL COMMENT '分享码(链接标识)',
  `extract_code` VARCHAR(8)  NULL COMMENT '提取码, 空则无需',
  `expire_at`    DATETIME    NULL COMMENT '过期时间, NULL为永久',
  `status`       TINYINT     NOT NULL DEFAULT 1 COMMENT '状态: 1有效 2已取消 3已过期',
  `created_at`   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_share_code` (`share_code`),
  KEY `idx_tenant` (`tenant_id`, `sharer_id`)
) ENGINE=InnoDB COMMENT='分享表';

CREATE TABLE IF NOT EXISTS `operation_log` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id`   BIGINT       NULL COMMENT '租户ID',
  `user_id`     BIGINT       NOT NULL COMMENT '操作人',
  `action`      VARCHAR(32)  NOT NULL COMMENT '动作: UPLOAD/DOWNLOAD/DELETE/RESTORE/SHARE...',
  `target_type` VARCHAR(32)  NULL COMMENT '目标类型: FILE/USER/TENANT...',
  `target_id`   BIGINT       NULL COMMENT '目标ID',
  `detail`      VARCHAR(512) NULL COMMENT '补充信息',
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tenant_time` (`tenant_id`, `created_at`)
) ENGINE=InnoDB COMMENT='操作日志表';

