-- 原子维护热度最高的 500 条评论，避免并发更新时超出上限。
local key = KEYS[1]
local limit = 500
if redis.call('EXISTS', key) == 0 then return -1 end
for i = 1, #ARGV, 2 do
    local member = ARGV[i]
    local score = tonumber(ARGV[i + 1])
    local oldScore = redis.call('ZSCORE', key, member)
    if oldScore then
        redis.call('ZADD', key, score, member)
    elseif redis.call('ZCARD', key) < limit then
        redis.call('ZADD', key, score, member)
    else
        local minEntry = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
        if #minEntry > 0 and score > tonumber(minEntry[2]) then
            redis.call('ZREM', key, minEntry[1])
            redis.call('ZADD', key, score, member)
        end
    end
end
return 0
