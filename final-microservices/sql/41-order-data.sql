-- =============================================================
-- order_db 初始化数据（B5a）
-- 1 笔已完成（评价用）、1 笔 20 分钟前创建且未支付（超时取消演示用）
-- 商品指向 product_db 中的 5（SOLD）与 1（LOCKED），与 product 数据保持一致
-- =============================================================

USE `order_db`;

INSERT INTO `order` (`id`,`order_no`,`product_id`,`buyer_id`,`seller_id`,`product_title`,`product_cover`,
                     `buyer_nickname`,`seller_nickname`,`amount`,`origin`,`offer_id`,`status`,
                     `pay_time`,`ship_time`,`finish_time`,`create_time`) VALUES
 (1,'ORD202512200001',5,3,5,'阿迪达斯篮球','/uploads/demo/ball.jpg','小明','数码小铺',
  120.00,'DIRECT',NULL,'COMPLETED','2025-12-20 10:01:00','2025-12-20 14:00:00','2025-12-21 09:00:00','2025-12-20 10:00:00'),
 (2,'ORD202512210001',1,4,5,'罗技无线鼠标 M330','/uploads/demo/mouse.jpg','小红','数码小铺',
  89.00,'DIRECT',NULL,'UNPAID',NULL,NULL,NULL, DATE_SUB(NOW(), INTERVAL 20 MINUTE));
