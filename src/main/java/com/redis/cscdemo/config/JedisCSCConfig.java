package com.redis.cscdemo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.UnifiedJedis;
import redis.clients.jedis.RedisProtocol;
import redis.clients.jedis.csc.Cache;
import redis.clients.jedis.csc.CacheConfig;
import redis.clients.jedis.csc.CacheFactory;
import redis.clients.jedis.csc.DefaultCacheable;
import redis.clients.jedis.commands.ProtocolCommand;

import java.util.List;

@Configuration
public class JedisCSCConfig {

    @Value("${redis.host:localhost}")
    private String host;
    @Value("${redis.port:6379}")
    private int port;
    @Value("${redis.password:}")
    private String password;
    @Value("${redis.csc.prefix:hot:}")
    private String cscPrefix;

    @Bean(destroyMethod = "close")
    public UnifiedJedis jedisClient(Cache jedisCache) {
        HostAndPort ep = new HostAndPort(host, port);
        DefaultJedisClientConfig.Builder b = DefaultJedisClientConfig.builder().protocol(RedisProtocol.RESP3);
        if (password != null && !password.isEmpty())
            b.password(password);
        DefaultJedisClientConfig cfg = b.build();
        return new UnifiedJedis(ep, cfg, jedisCache);
    }

    @Bean
    public Cache jedisCache() {
        CacheConfig cacheCfg = CacheConfig.builder().maxSize(1_000).cacheable(new DefaultCacheable() {

            @Override
            public boolean isCacheable(ProtocolCommand command, List<Object> keys) {
                if (!isDefaultCacheableCommand(command) || keys == null || keys.isEmpty())
                    return false;
                for (Object k : keys) {
                    String s = String.valueOf(k);
                    if (!s.startsWith(cscPrefix))
                        return false;
                }
                return true;
            }
        }).build();
        return CacheFactory.getCache(cacheCfg);
    }

}

