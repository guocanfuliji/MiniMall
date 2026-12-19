-- 初始化数据库与业务账号（用 MySQL root 执行一次）
-- 用法：mysql -h127.0.0.1 -uroot -p < sql/init.sql
-- 业务账号密码可通过环境变量 DB_PASSWORD 覆盖，需同步修改应用配置。

CREATE DATABASE IF NOT EXISTS mini_mall DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'mall'@'localhost' IDENTIFIED BY 'Mall@2026dev';
CREATE USER IF NOT EXISTS 'mall'@'127.0.0.1' IDENTIFIED BY 'Mall@2026dev';

GRANT ALL PRIVILEGES ON mini_mall.* TO 'mall'@'localhost';
GRANT ALL PRIVILEGES ON mini_mall.* TO 'mall'@'127.0.0.1';
FLUSH PRIVILEGES;
