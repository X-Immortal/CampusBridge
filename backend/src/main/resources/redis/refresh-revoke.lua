local revoked = {}
for _,sid in ipairs(redis.call('ZRANGE', KEYS[1], 0, -1)) do
  if sid ~= ARGV[1] then
    redis.call('ZREM', KEYS[1], sid)
    if redis.call('DEL', ARGV[2] .. sid) > 0 then table.insert(revoked, sid) end
  end
end
return revoked
