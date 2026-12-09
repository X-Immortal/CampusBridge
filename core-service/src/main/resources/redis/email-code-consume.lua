local code = redis.call('GET', KEYS[1])
if not code or string.sub(code, -64) ~= ARGV[1] then return 0 end
return redis.call('DEL', KEYS[1])
