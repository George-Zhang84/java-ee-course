-- =============================================================
-- notify_db 表结构（B6：站内消息 + 事件消费幂等账本）
-- notification   : 每个用户自己的消息，读状态按人维护
-- consumed_event : 已消费事件，event_id 唯一索引即为幂等闸门
-- =============================================================

USE `notify_db`;

DROP TABLE IF EXISTS `consumed_event`;
DROP TABLE IF EXISTS `notification`;

CREATE TABLE `notification` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT       NOT NULL COMMENT '接收人',
  `type`        VARCHAR(16)  NOT NULL DEFAULT 'SYSTEM' COMMENT 'ORDER / BARGAIN / AUDIT / SYSTEM',
  `title`       VARCHAR(64)  NOT NULL,
  `content`     VARCHAR(500)          DEFAULT NULL,
  `biz_id`      BIGINT                DEFAULT NULL COMMENT '关联业务 id（订单/报价单）',
  `read_flag`   TINYINT      NOT NULL DEFAULT 0 COMMENT '0 未读 / 1 已读',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`,`read_flag`,`id`),
  KEY `idx_user_time` (`user_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内通知';

CREATE TABLE `consumed_event` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `event_id`    VARCHAR(80) NOT NULL COMMENT '上游 outbox eventId:接收人',
  `event_type`  VARCHAR(32)          DEFAULT NULL,
  `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_id` (`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='已消费事件（幂等账本）';
