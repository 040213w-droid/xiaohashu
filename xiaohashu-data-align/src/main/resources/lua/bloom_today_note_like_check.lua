-- 通用日增量布隆过滤器检查脚本。

local key = KEYS[1] -- 操作的 Redis Key
local businessId = ARGV[1] -- 待检查的业务 ID

-- 使用 EXISTS 命令检查布隆过滤器是否存在
local exists = redis.call('EXISTS', key)
if exists == 0 then
    -- 创建布隆过滤器
    redis.call('BF.ADD', key, '')
    -- 每日数据只需保留到次日任务处理完成，教程设置为 20 小时。
    redis.call("EXPIRE", key, 20*60*60)
end

-- 校验该变更数据是否已经存在(1 表示已存在，0 表示不存在)
return redis.call('BF.EXISTS', key, businessId)
