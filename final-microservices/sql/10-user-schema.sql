-- =============================================================
-- user_db 表结构（B2a：认证 + RBAC + 日志）
-- 服务边界：auth（只读） / user（读写）
-- 注意：sys_user.balance 是过渡字段，B4 迁移到 wallet_db.wallet_account 后删除，
--       报告第 11 节会说明"渐进式数据拆分"的原因与步骤。
-- =============================================================

USE `user_db`;

DROP TABLE IF EXISTS `sys_role_permission`;
DROP TABLE IF EXISTS `sys_user_role`;
DROP TABLE IF EXISTS `sys_permission`;
DROP TABLE IF EXISTS `sys_role`;
DROP TABLE IF EXISTS `sys_user`;
DROP TABLE IF EXISTS `login_log`;
DROP TABLE IF EXISTS `audit_log`;

CREATE TABLE `sys_user` (
  `id`           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`     VARCHAR(32)   NOT NULL                COMMENT '登录名',
  `password`     VARCHAR(100)  NOT NULL                COMMENT 'BCrypt 密文',
  `nickname`     VARCHAR(32)   NOT NULL                COMMENT '昵称',
  `phone`        VARCHAR(20)            DEFAULT NULL   COMMENT '手机号',
  `email`        VARCHAR(64)            DEFAULT NULL   COMMENT '邮箱',
  `avatar`       VARCHAR(255)           DEFAULT NULL   COMMENT '头像 URL',
  `balance`      DECIMAL(12,2) NOT NULL DEFAULT 0.00   COMMENT '过渡字段：B4 迁移至 wallet_db',
  `credit_score` INT           NOT NULL DEFAULT 100    COMMENT '信用分（0~150）',
  `status`       TINYINT       NOT NULL DEFAULT 1      COMMENT '1 正常 0 禁用',
  `create_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除 1 已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE `sys_role` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `code`        VARCHAR(32) NOT NULL COMMENT '角色编码',
  `name`        VARCHAR(32) NOT NULL COMMENT '角色名称',
  `description` VARCHAR(128)         DEFAULT NULL,
  `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

CREATE TABLE `sys_user_role` (
  `id`      BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `role_id` BIGINT NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`),
  KEY `idx_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联';

CREATE TABLE `sys_permission` (
  `id`        BIGINT      NOT NULL AUTO_INCREMENT,
  `code`      VARCHAR(64) NOT NULL COMMENT '权限码，如 product:publish',
  `name`      VARCHAR(64) NOT NULL,
  `type`      VARCHAR(16) NOT NULL COMMENT 'MENU/BUTTON/API',
  `parent_id` BIGINT      NOT NULL DEFAULT 0,
  `path`      VARCHAR(128)         DEFAULT NULL COMMENT '前端路由或接口路径',
  `icon`      VARCHAR(32)          DEFAULT NULL,
  `sort`      INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限表';

CREATE TABLE `sys_role_permission` (
  `id`            BIGINT NOT NULL AUTO_INCREMENT,
  `role_id`       BIGINT NOT NULL,
  `permission_id` BIGINT NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_perm` (`role_id`,`permission_id`),
  KEY `idx_perm` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限关联';

CREATE TABLE `login_log` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT                DEFAULT NULL,
  `username`    VARCHAR(32)  NOT NULL,
  `ip`          VARCHAR(64)           DEFAULT NULL,
  `user_agent`  VARCHAR(255)          DEFAULT NULL,
  `success`     TINYINT      NOT NULL DEFAULT 1,
  `msg`         VARCHAR(255)          DEFAULT NULL,
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_create` (`username`,`create_time`),
  KEY `idx_create` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录日志';

CREATE TABLE `audit_log` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT               DEFAULT NULL,
  `username`    VARCHAR(32)          DEFAULT NULL,
  `module`      VARCHAR(32)  NOT NULL COMMENT '业务模块',
  `action`      VARCHAR(64)  NOT NULL COMMENT '动作描述',
  `method`      VARCHAR(128)          DEFAULT NULL COMMENT 'Java 方法',
  `uri`         VARCHAR(255)          DEFAULT NULL,
  `ip`          VARCHAR(64)           DEFAULT NULL,
  `params`      TEXT                  COMMENT '入参摘要（脱敏后）',
  `result`      VARCHAR(16)  NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAIL',
  `cost_ms`     INT          NOT NULL DEFAULT 0,
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_create` (`create_time`),
  KEY `idx_user` (`user_id`),
  KEY `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作审计日志';
