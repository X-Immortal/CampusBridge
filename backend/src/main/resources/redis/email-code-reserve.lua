if tonumber(redis.call('GET', KEYS[3]) or 0) >= tonumber(ARGV[3]) or
   tonumber(redis.call('GET', KEYS[4]) or 0) >= tonumber(ARGV[4]) then return -1 end
local cooldown = redis.call('PTTL', KEYS[2])
if cooldown >= 0 then return math.max(1, math.ceil(cooldown / 1000)) end
redis.call('SET', KEYS[1], ARGV[1], 'EX', 600)
redis.call('SET', KEYS[2], ARGV[2], 'EX', 60)
for i = 3,4 do
  if redis.call('INCR', KEYS[i]) == 1 then redis.call('EXPIRE', KEYS[i], 172800) end
end
return 0
