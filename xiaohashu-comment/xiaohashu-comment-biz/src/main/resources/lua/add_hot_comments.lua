-- 仅在热门评论缓存已经初始化时追加新一级评论，防止创建不完整的 ZSet。
local key = KEYS[1]
local limit = 500
if redis.call('EXISTS', key) == 0 then return -1 end
local size = redis.call('ZCARD', key)
for i = 1, #ARGV, 2 do
    if size >= limit then break end
    redis.call('ZADD', key, ARGV[i + 1], ARGV[i])
    size = size + 1
end
return 0
