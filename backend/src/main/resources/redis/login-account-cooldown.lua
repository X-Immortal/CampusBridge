return math.ceil(math.max(0, redis.call('PTTL', KEYS[1])) / 1000)
