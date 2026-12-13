-- 批量初始化用户点赞笔记 ZSET，并设置过期时间
local key = KEYS[1]
local zaddArgs = {}

for i = 1, #ARGV - 1, 2 do
    table.insert(zaddArgs, ARGV[i])
    table.insert(zaddArgs, ARGV[i + 1])
end

redis.call('ZADD', key, unpack(zaddArgs))
redis.call('EXPIRE', key, ARGV[#ARGV])
return 0
