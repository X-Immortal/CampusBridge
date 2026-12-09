local now = tonumber(redis.call('TIME')[1])
redis.call('HSET', KEYS[1], 'current', ARGV[1])
redis.call('EXPIRE', KEYS[1], ARGV[2])
redis.call('ZREMRANGEBYSCORE', KEYS[2], '-inf', now)
redis.call('ZADD', KEYS[2], now + ARGV[2], ARGV[3])
redis.call('EXPIRE', KEYS[2], ARGV[2])
if #KEYS == 4 then
  local current = redis.call('HGET', KEYS[3], 'current')
  if current and (current == ARGV[4] or redis.call('HEXISTS', KEYS[3], ARGV[4]) == 1) then
    redis.call('DEL', KEYS[3])
    redis.call('ZREM', KEYS[4], ARGV[5])
    return 1
  end
end
return 0
