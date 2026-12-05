local current = redis.call('HGET', KEYS[1], 'current')
if not current then return 0 end
if current ~= ARGV[1] and redis.call('HEXISTS', KEYS[1], ARGV[1]) == 0 then return 0 end
if ARGV[3] == 'logout' or current ~= ARGV[1] then
  redis.call('DEL', KEYS[1])
  redis.call('ZREM', KEYS[2], ARGV[4])
  return -1
end
if ARGV[3] == 'rotate' then
  redis.call('HSET', KEYS[1], ARGV[1], 'used', 'current', ARGV[2])
end
return math.ceil(redis.call('PTTL', KEYS[1]) / 1000)
