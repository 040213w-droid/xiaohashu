-- 笔记正文使用独立 Keyspace，单机开发环境的副本数设置为 1。
CREATE KEYSPACE IF NOT EXISTS xiaohashu
WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};

-- 正文 UUID 与 MySQL t_note.content_uuid 对应。
CREATE TABLE IF NOT EXISTS xiaohashu.note_content (
    id uuid PRIMARY KEY,
    content text
);

