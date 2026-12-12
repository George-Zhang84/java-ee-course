-- =============================================================
-- 校园二手商品交易微服务平台 —— 数据库初始化（第 0 步：建库）
-- 一个 MySQL 实例、5 个 schema，对应 5 个服务的数据边界
-- 执行：docker exec -i mysql-rbac mysql -uroot -p123456 --default-character-set=utf8mb4 < 00-create-databases.sql
-- =============================================================

CREATE DATABASE IF NOT EXISTS `user_db`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

CREATE DATABASE IF NOT EXISTS `product_db`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

CREATE DATABASE IF NOT EXISTS `order_db`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

CREATE DATABASE IF NOT EXISTS `wallet_db`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

CREATE DATABASE IF NOT EXISTS `notify_db`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
