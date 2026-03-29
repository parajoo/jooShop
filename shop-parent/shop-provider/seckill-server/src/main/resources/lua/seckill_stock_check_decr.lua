-- KEYS[1] = stock hash key, e.g. seckillStockCount:10
-- ARGV[1] = seckillId (field)

local hashKey = KEYS[1]
local field = ARGV[1]

local current = tonumber(redis.call('HGET', hashKey, field) or '0')
if current <= 0 then
  return -1
end

local remain = redis.call('HINCRBY', hashKey, field, -1)
return remain