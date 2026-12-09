-- Redis determina o relógio para manter limites consistentes entre instâncias.
local time = redis.call('TIME')
local now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)
redis.call('ZREMRANGEBYSCORE', KEYS[5], '-inf', now)
local cost = tonumber(ARGV[6])
if tonumber(redis.call('GET', KEYS[1]) or '0') >= tonumber(ARGV[1])
    or tonumber(redis.call('GET', KEYS[2]) or '0') >= tonumber(ARGV[2])
    or tonumber(redis.call('GET', KEYS[3]) or '0') >= tonumber(ARGV[3])
    or redis.call('ZCARD', KEYS[5]) >= tonumber(ARGV[4])
    or tonumber(redis.call('GET', KEYS[4]) or '0') + cost > tonumber(ARGV[5]) then
    return 0
end
for i = 1, 4 do
    local amount = i == 4 and cost or 1
    redis.call('INCRBY', KEYS[i], amount)
    if redis.call('PTTL', KEYS[i]) < 0 then
        redis.call('PEXPIRE', KEYS[i], i == 1 and 60000 or 86400000)
    end
end
-- Lease de recuperação após queda do processo; não é liberado no timeout da espera.
redis.call('ZADD', KEYS[5], now + 900000, ARGV[7])
redis.call('PEXPIRE', KEYS[5], 900000)
return 1
