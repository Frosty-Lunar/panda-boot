-- 接口日志搜索表单支持按客户端 IP 等值筛选;该列此前无索引,
-- 不带时间范围的筛选会退化为全表扫描(数据量随保留期增长)。
CREATE INDEX `idx_client_ip` ON `system_api_log` (`client_ip`);
