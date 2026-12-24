local code = redis.call('GET', KEYS[1])
if not code or string.sub(code, -64) ~= ARGV[1] then return 0 end
if KEYS[2] then
    redis.call('SET', KEYS[2], ARGV[2], 'EX', ARGV[3])
end
return redis.call('DEL', KEYS[1])
