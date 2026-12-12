-- =============================================================
-- wallet_db 初始化数据（B4）：把 sys_user.balance 迁移到 wallet_account
-- 迁移后 sys_user.balance 保留但不再写入（过渡字段，B9 可清理）
-- =============================================================

USE `wallet_db`;

INSERT INTO `wallet_account` (`user_id`, `balance`)
SELECT `id`, `balance` FROM `user_db`.`sys_user`
ON DUPLICATE KEY UPDATE `balance` = VALUES(`balance`);
