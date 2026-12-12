-- =============================================================
-- user_db 初始化数据（B2a）
-- 6 个演示账号密码均为 123456（BCrypt cost=10），与实验四完全一致，保证前端联调时账号可用
-- =============================================================

USE `user_db`;

-- 角色（4 个）
INSERT INTO `sys_role` (`id`,`code`,`name`,`description`) VALUES
 (1,'SUPER_ADMIN','超级管理员','拥有全部权限（31 项），可管理角色与权限矩阵'),
 (2,'ADMIN','管理员','审核商品、管理用户、查看看板与审计（12 项，不含个人买卖功能）'),
 (3,'USER','普通用户','人人可买可卖：浏览、下单、发布商品、议价、钱包、评价（20 项）'),
 (4,'SELLER','认证卖家','仅作"已认证店铺"身份标识，功能权限与 USER 完全一致（20 项）');

-- 权限（12 菜单 + 19 按钮/接口 = 31 项）
INSERT INTO `sys_permission` (`id`,`code`,`name`,`type`,`parent_id`,`path`,`icon`,`sort`) VALUES
 ( 1,'menu:home',        '首页',       'MENU',0,'/home',        'HomeFilled', 1),
 ( 2,'menu:product',     '商品市场',   'MENU',0,'/products',    'Goods',      2),
 ( 3,'menu:order',       '我的订单',   'MENU',0,'/orders',      'List',       3),
 ( 4,'menu:bargain',     '议价消息',   'MENU',0,'/bargains',    'ChatDotRound',4),
 ( 5,'menu:wallet',      '我的钱包',   'MENU',0,'/wallet',      'Wallet',     5),
 ( 6,'menu:profile',     '个人中心',   'MENU',0,'/profile',     'User',       6),
 ( 7,'menu:mine',        '我的商品',   'MENU',0,'/my-products', 'Sell',       7),
 ( 8,'menu:admin:pending','商品审核',  'MENU',0,'/admin/pending','Checked',   8),
 ( 9,'menu:admin:user',  '用户管理',   'MENU',0,'/admin/users', 'UserFilled', 9),
 (10,'menu:admin:role',  '角色权限',   'MENU',0,'/admin/roles', 'Setting',   10),
 (11,'menu:admin:audit', '审计日志',   'MENU',0,'/admin/audit', 'Document',  11),
 (12,'menu:admin:dashboard','数据看板','MENU',0,'/admin/dashboard','DataLine',12),
 (13,'product:publish',  '发布商品',   'BUTTON',0,NULL,NULL,20),
 (14,'product:edit',     '编辑商品',   'BUTTON',0,NULL,NULL,21),
 (15,'product:offline',  '下架商品',   'BUTTON',0,NULL,NULL,22),
 (16,'product:audit',    '审核商品',   'BUTTON',0,NULL,NULL,23),
 (17,'product:force-offline','强制下架','BUTTON',0,NULL,NULL,24),
 (18,'order:pay',        '支付订单',   'BUTTON',0,NULL,NULL,30),
 (19,'order:ship',       '订单发货',   'BUTTON',0,NULL,NULL,31),
 (20,'order:confirm',    '确认收货',   'BUTTON',0,NULL,NULL,32),
 (21,'order:cancel',     '取消订单',   'BUTTON',0,NULL,NULL,33),
 (22,'bargain:offer',    '发起还价',   'BUTTON',0,NULL,NULL,40),
 (23,'bargain:handle',   '处理还价',   'BUTTON',0,NULL,NULL,41),
 (24,'wallet:recharge',  '钱包充值',   'BUTTON',0,NULL,NULL,50),
 (25,'review:create',    '发表评价',   'BUTTON',0,NULL,NULL,60),
 (26,'user:manage',      '用户管理',   'API',   0,NULL,NULL,70),
 (27,'role:manage',      '角色管理',   'API',   0,NULL,NULL,71),
 (28,'audit:view',       '审计查看',   'API',   0,NULL,NULL,72),
 (29,'dashboard:view',   '看板查看',   'API',   0,NULL,NULL,73),
 (30,'menu:favorites',   '我的收藏',   'MENU',  0,'/favorites',    'Star',13),
 (31,'menu:message',     '站内消息',   'MENU',  0,'/notifications','Bell',14);

-- 角色-权限（SUPER_ADMIN 31 / ADMIN 12 / USER 20 / SELLER 20）
INSERT INTO `sys_role_permission` (`role_id`,`permission_id`) VALUES
 (1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),(1,9),(1,10),(1,11),(1,12),
 (1,13),(1,14),(1,15),(1,16),(1,17),(1,18),(1,19),(1,20),(1,21),(1,22),(1,23),
 (1,24),(1,25),(1,26),(1,27),(1,28),(1,29),(1,30),(1,31),
 (2,1),(2,2),(2,6),(2,8),(2,9),(2,11),(2,12),(2,16),(2,17),(2,26),(2,28),(2,29),
 (3,1),(3,2),(3,3),(3,4),(3,5),(3,6),(3,7),(3,13),(3,14),(3,15),(3,18),(3,19),(3,20),
 (3,21),(3,22),(3,23),(3,24),(3,25),(3,30),(3,31),
 (4,1),(4,2),(4,3),(4,4),(4,5),(4,6),(4,7),(4,13),(4,14),(4,15),(4,18),(4,19),
 (4,20),(4,21),(4,22),(4,23),(4,24),(4,25),(4,30),(4,31);

-- 用户（密码均为 123456）
INSERT INTO `sys_user` (`id`,`username`,`password`,`nickname`,`phone`,`email`,`balance`,`credit_score`,`status`) VALUES
 (1,'admin',   '$2a$10$ZzHFJC.VzjTfsCEmwNRMduoem4jzutNjtBpshcDRpQCF46m3.dwCC','超级管理员','13800000001','admin@campus.edu',   0.00,100,1),
 (2,'manager', '$2a$10$ZzHFJC.VzjTfsCEmwNRMduoem4jzutNjtBpshcDRpQCF46m3.dwCC','管理员',   '13800000002','manager@campus.edu', 0.00,100,1),
 (3,'buyer1',  '$2a$10$ZzHFJC.VzjTfsCEmwNRMduoem4jzutNjtBpshcDRpQCF46m3.dwCC','小明',     '13800000003','buyer1@campus.edu',1200.00,105,1),
 (4,'buyer2',  '$2a$10$ZzHFJC.VzjTfsCEmwNRMduoem4jzutNjtBpshcDRpQCF46m3.dwCC','小红',     '13800000004','buyer2@campus.edu', 500.00,100,1),
 (5,'seller1', '$2a$10$ZzHFJC.VzjTfsCEmwNRMduoem4jzutNjtBpshcDRpQCF46m3.dwCC','数码小铺', '13800000005','seller1@campus.edu', 240.00,102,1),
 (6,'seller2', '$2a$10$ZzHFJC.VzjTfsCEmwNRMduoem4jzutNjtBpshcDRpQCF46m3.dwCC','旧书摊',   '13800000006','seller2@campus.edu',  15.00, 98,1);

-- 用户-角色：seller1/seller2 同时具备 USER + SELLER（多角色 RBAC）
INSERT INTO `sys_user_role` (`user_id`,`role_id`) VALUES
 (1,1),(2,2),(3,3),(4,3),(5,3),(5,4),(6,3),(6,4);

-- 示例登录日志（让审计页有初始数据）
INSERT INTO `login_log` (`user_id`,`username`,`ip`,`user_agent`,`success`,`msg`) VALUES
 (1,'admin','127.0.0.1','Mozilla/5.0 (Windows NT 10.0; Win64; x64) Demo',1,'登录成功'),
 (3,'buyer1','127.0.0.1','Mozilla/5.0 (Windows NT 10.0; Win64; x64) Demo',1,'登录成功');
