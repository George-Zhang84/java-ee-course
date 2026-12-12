-- =============================================================
-- product_db 表结构（B3b）
-- 服务边界：product（商品/分类/收藏/图片）
-- =============================================================

USE `product_db`;

DROP TABLE IF EXISTS `favorite`;
DROP TABLE IF EXISTS `product_image`;
DROP TABLE IF EXISTS `product`;
DROP TABLE IF EXISTS `category`;

CREATE TABLE `category` (
  `id`     BIGINT      NOT NULL AUTO_INCREMENT,
  `name`   VARCHAR(32) NOT NULL,
  `icon`   VARCHAR(64)          DEFAULT NULL,
  `sort`   INT         NOT NULL DEFAULT 0,
  `status` TINYINT     NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类';

CREATE TABLE `product` (
  `id`            BIGINT        NOT NULL AUTO_INCREMENT,
  `seller_id`     BIGINT        NOT NULL COMMENT '卖家用户 id',
  `category_id`   BIGINT        NOT NULL COMMENT '分类 id',
  `title`         VARCHAR(64)   NOT NULL COMMENT '标题',
  `description`   VARCHAR(1000)          DEFAULT NULL,
  `price`         DECIMAL(10,2) NOT NULL COMMENT '售价',
  `min_price`     DECIMAL(10,2)          DEFAULT NULL COMMENT '卖家底价，不对外返回',
  `allow_bargain` TINYINT       NOT NULL DEFAULT 1 COMMENT '1 允许议价',
  `condition_level` VARCHAR(16)          DEFAULT '99新' COMMENT '成色',
  `location`      VARCHAR(64)            DEFAULT NULL COMMENT '交易地点',
  `cover_url`     VARCHAR(255)           DEFAULT NULL COMMENT '封面图',
  `status`        VARCHAR(16)   NOT NULL DEFAULT 'PENDING'
                  COMMENT 'PENDING/ON_SALE/LOCKED/SOLD/REJECTED/OFF_SHELF',
  `audit_remark`  VARCHAR(255)           DEFAULT NULL COMMENT '审核意见',
  `views`         INT           NOT NULL DEFAULT 0 COMMENT '浏览量',
  `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_status_cate` (`status`,`category_id`),
  KEY `idx_seller` (`seller_id`),
  KEY `idx_price` (`price`),
  KEY `idx_create` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

CREATE TABLE `product_image` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `product_id` BIGINT       NOT NULL,
  `url`        VARCHAR(255) NOT NULL,
  `sort`       INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品多图';

CREATE TABLE `favorite` (
  `id`          BIGINT   NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT   NOT NULL,
  `product_id`  BIGINT   NOT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_product` (`user_id`,`product_id`),
  KEY `idx_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏夹';
