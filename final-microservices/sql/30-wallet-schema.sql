-- =============================================================
-- wallet_db 表结构（B4：钱包从 sys_user.balance 独立成账户）
-- =============================================================

USE `wallet_db`;

DROP TABLE IF EXISTS `idempotency_record`;
DROP TABLE IF EXISTS `wallet_log`;
DROP TABLE IF EXISTS `wallet_account`;

CREATE TABLE `wallet_account` (
  `id`          BIGINT        NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT        NOT NULL COMMENT '用户 id',
  `balance`     DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '可用余额',
  `version`     INT           NOT NULL DEFAULT 0 COMMENT '版本号（辅助乐观并发排查）',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='钱包账户';

CREATE TABLE `wallet_log` (
  `id`            BIGINT        NOT NULL AUTO_INCREMENT,
  `user_id`       BIGINT        NOT NULL,
  `type`          VARCHAR(16)   NOT NULL COMMENT 'RECHARGE 充值 / PAY 支付 / INCOME 卖家入账 / REFUND 退款',
  `amount`        DECIMAL(12,2) NOT NULL COMMENT '正数收入，负数支出',
  `balance_after` DECIMAL(12,2) NOT NULL COMMENT '变动后余额（对账用）',
  `biz_type`      VARCHAR(32)            DEFAULT NULL COMMENT '关联业务类型',
  `biz_id`        BIGINT                 DEFAULT NULL COMMENT '关联业务 id',
  `remark`        VARCHAR(255)           DEFAULT NULL,
  `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_create` (`user_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资金流水';

CREATE TABLE `idempotency_record` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `idem_key`    VARCHAR(64)  NOT NULL COMMENT '幂等键（业务方生成，如 orderNo:PAY）',
  `biz_type`    VARCHAR(32)  NOT NULL COMMENT '业务类型',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_idem_key` (`idem_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='幂等记录（同一键只处理一次）';
