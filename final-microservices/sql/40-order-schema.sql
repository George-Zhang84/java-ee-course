-- =============================================================
-- order_db 表结构（B5a：订单 + 本地消息表；议价/评价表先建，B5b/B5c 使用）
-- 订单增加商品与买卖双方快照列，列表页无需逐个 Feign 回查
-- =============================================================

USE `order_db`;

DROP TABLE IF EXISTS `review`;
DROP TABLE IF EXISTS `bargain_offer`;
DROP TABLE IF EXISTS `outbox_message`;
DROP TABLE IF EXISTS `order`;

CREATE TABLE `order` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT,
  `order_no`        VARCHAR(32)   NOT NULL COMMENT '业务单号',
  `product_id`      BIGINT        NOT NULL,
  `buyer_id`        BIGINT        NOT NULL,
  `seller_id`       BIGINT        NOT NULL,
  `product_title`   VARCHAR(64)            DEFAULT NULL COMMENT '商品标题快照',
  `product_cover`   VARCHAR(255)           DEFAULT NULL COMMENT '商品封面快照',
  `buyer_nickname`  VARCHAR(32)            DEFAULT NULL COMMENT '买家昵称快照',
  `seller_nickname` VARCHAR(32)            DEFAULT NULL COMMENT '卖家昵称快照',
  `amount`          DECIMAL(10,2) NOT NULL COMMENT '成交金额',
  `origin`          VARCHAR(16)   NOT NULL DEFAULT 'DIRECT' COMMENT 'DIRECT / BARGAIN',
  `offer_id`        BIGINT                 DEFAULT NULL COMMENT '议价成交对应报价单',
  `status`          VARCHAR(16)   NOT NULL DEFAULT 'UNPAID'
                    COMMENT 'UNPAID / PAID / SHIPPED / COMPLETED / CANCELLED',
  `pay_time`        DATETIME               DEFAULT NULL,
  `ship_time`       DATETIME               DEFAULT NULL,
  `finish_time`     DATETIME               DEFAULT NULL,
  `cancel_reason`   VARCHAR(255)           DEFAULT NULL,
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  UNIQUE KEY `uk_offer` (`offer_id`),
  KEY `idx_buyer_status` (`buyer_id`,`status`),
  KEY `idx_seller_status` (`seller_id`,`status`),
  KEY `idx_status_create` (`status`,`create_time`),
  KEY `idx_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

CREATE TABLE `outbox_message` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT,
  `event_id`        VARCHAR(64)  NOT NULL COMMENT '事件 id（消费端幂等键）',
  `event_type`      VARCHAR(32)  NOT NULL COMMENT 'ORDER_CREATED / ORDER_PAID / ORDER_CANCELLED ...',
  `biz_type`        VARCHAR(32)  NOT NULL COMMENT '业务类型',
  `biz_id`          BIGINT                DEFAULT NULL COMMENT '业务 id',
  `payload`         TEXT                  COMMENT '事件体（JSON）',
  `status`          VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / SENT / FAILED',
  `retry_count`     INT          NOT NULL DEFAULT 0,
  `next_retry_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_id` (`event_id`),
  KEY `idx_status_retry` (`status`,`next_retry_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='本地消息表（可靠事件投递）';

CREATE TABLE `bargain_offer` (
  `id`           BIGINT        NOT NULL AUTO_INCREMENT,
  `product_id`   BIGINT        NOT NULL,
  `buyer_id`     BIGINT        NOT NULL,
  `seller_id`    BIGINT        NOT NULL,
  `offer_price`  DECIMAL(10,2) NOT NULL,
  `message`      VARCHAR(255)           DEFAULT NULL,
  `status`       VARCHAR(16)   NOT NULL DEFAULT 'PENDING'
                 COMMENT 'PENDING / ACCEPTED / REJECTED / CANCELLED / EXPIRED',
  `expire_time`  DATETIME      NOT NULL,
  `handled_time` DATETIME               DEFAULT NULL,
  `create_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_product_status` (`product_id`,`status`),
  KEY `idx_seller_status` (`seller_id`,`status`),
  KEY `idx_buyer` (`buyer_id`),
  KEY `idx_expire` (`status`,`expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='议价报价单';

CREATE TABLE `review` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `order_id`      BIGINT       NOT NULL,
  `product_id`    BIGINT       NOT NULL,
  `reviewer_id`   BIGINT       NOT NULL,
  `reviewee_id`   BIGINT       NOT NULL,
  `reviewer_role` VARCHAR(8)   NOT NULL COMMENT 'BUYER / SELLER',
  `score`         TINYINT      NOT NULL COMMENT '1~5 星',
  `content`       VARCHAR(500)          DEFAULT NULL,
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_reviewer` (`order_id`,`reviewer_id`),
  KEY `idx_product` (`product_id`),
  KEY `idx_reviewee` (`reviewee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单评价';
