-- 二十四、二十五章评论功能数据库变更（请在目标 MySQL 执行一次）
-- 先判断字段是否存在，再按实际数据库版本执行，避免重复执行时报错。
ALTER TABLE t_comment ADD COLUMN first_reply_comment_id BIGINT UNSIGNED DEFAULT 0 COMMENT '最早回复的评论ID (只有一级评论需要)';
ALTER TABLE t_comment ADD COLUMN child_comment_total BIGINT NOT NULL DEFAULT 0 COMMENT '子评论总数';
ALTER TABLE t_comment ADD COLUMN heat DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '评论热度';
CREATE INDEX idx_comment_note_level_heat ON t_comment(note_id, level, heat, id);
CREATE INDEX idx_comment_parent_create ON t_comment(parent_id, create_time, id);

-- 点赞表应有唯一索引，配合 insert ignore 实现用户对同一评论的幂等点赞。
CREATE UNIQUE INDEX uk_comment_like_user_comment ON t_comment_like(user_id, comment_id);
