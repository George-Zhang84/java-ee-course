-- =============================================================
-- 演示数据复位脚本（可重复执行）
-- 用途：自动化测试前把 6 个演示账号恢复到初始状态（密码 123456、状态正常），
--       并清理测试过程中注册的 flow* 账号，保证用例可重复运行。
-- 注意：不要把本脚本放在生产环境执行。
-- =============================================================

USE `user_db`;

UPDATE `sys_user`
SET `password` = '$2a$10$ZzHFJC.VzjTfsCEmwNRMduoem4jzutNjtBpshcDRpQCF46m3.dwCC',
    `status`   = 1
WHERE `username` IN ('admin', 'manager', 'buyer1', 'buyer2', 'seller1', 'seller2');

DELETE ur FROM `sys_user_role` ur
JOIN `sys_user` u ON u.id = ur.user_id
WHERE u.username LIKE 'flow%';

DELETE FROM `sys_user` WHERE `username` LIKE 'flow%';
