-- =============================================================
-- product_db 初始化数据（B3b）
-- 6 个分类 + 6 件商品（覆盖 ON_SALE / LOCKED / PENDING / SOLD 四种状态）
-- cover_url 指向 file 服务的 /uploads/demo/*，与实验四演示图一致
-- =============================================================

USE `product_db`;

INSERT INTO `category` (`id`,`name`,`icon`,`sort`,`status`) VALUES
 (1,'电子数码','Cellphone',1,1),
 (2,'教材书籍','Reading',2,1),
 (3,'运动户外','Basketball',3,1),
 (4,'生活用品','House',4,1),
 (5,'服饰鞋包','ShoppingBag',5,1),
 (6,'其他','MoreFilled',6,1);

INSERT INTO `product` (`id`,`seller_id`,`category_id`,`title`,`description`,`price`,`min_price`,`allow_bargain`,`condition_level`,`location`,`cover_url`,`status`,`audit_remark`,`views`) VALUES
 (1,5,1,'罗技无线鼠标 M330','静音版，99新，换新鼠标了所以出掉。',89.00,70.00,1,'99新','三号宿舍楼下','/uploads/demo/mouse.jpg','LOCKED',NULL,36),
 (2,5,1,'机械键盘 青轴 87 键','手感极佳，吃灰很久了，可小刀。',200.00,170.00,1,'95新','图书馆门口','/uploads/demo/keyboard.jpg','ON_SALE',NULL,88),
 (3,6,2,'考研英语真题卷 2025','全新未写，买错版本了。',15.00,NULL,0,'全新','二食堂','/uploads/demo/book1.jpg','ON_SALE',NULL,12),
 (4,6,2,'Java 核心技术 卷1','书角有轻微磨损，内页无笔记。',50.00,40.00,1,'9成新','二食堂','/uploads/demo/book2.jpg','PENDING',NULL,0),
 (5,5,3,'阿迪达斯篮球','打了两次，手感很好。',120.00,100.00,1,'95新','东区球场','/uploads/demo/ball.jpg','SOLD',NULL,45),
 (6,6,4,'捷安特山地车 26 寸','毕业出，车况良好，可小刀。',300.00,250.00,1,'8成新','南门车棚','/uploads/demo/bike.jpg','ON_SALE',NULL,64);

INSERT INTO `product_image` (`product_id`,`url`,`sort`) VALUES
 (2,'/uploads/demo/keyboard.jpg',0),
 (6,'/uploads/demo/bike.jpg',0);
