-- 原子校验并更新用户点赞笔记 ZSET
local key = KEYS[1]
local noteId = ARGV[1]
local timestamp = ARGV[2]

if redis.call('EXISTS', key) == 0 then
    return -2
end

redis.call('ZADD', key, timestamp, noteId)
return 0
