if redis.call('EXISTS', KEYS[2]) == 1 then return math.max(1, redis.call('TTL', KEYS[2])) end
local n = redis.call('INCR', KEYS[1])
if n == 1 then redis.call('EXPIRE', KEYS[1], 600) end
if n >= 5 then
  redis.call('SET', KEYS[2], '1', 'EX', 60)
  redis.call('DEL', KEYS[1])
  return 60
end
return 0
