-- 第 27 章：已发布笔记使用 ID 游标分页。
-- 联合索引先过滤作者、状态和可见性，再按主键倒序读取，避免大 OFFSET 扫描。
ALTER TABLE `t_note`
    ADD INDEX `idx_creator_status_visible_id` (`creator_id`, `status`, `visible`, `id`);
