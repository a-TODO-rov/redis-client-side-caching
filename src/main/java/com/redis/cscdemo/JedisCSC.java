package com.redis.cscdemo;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.commands.ProtocolCommand;
import redis.clients.jedis.RedisProtocol;
import redis.clients.jedis.UnifiedJedis;
import redis.clients.jedis.csc.Cache;
import redis.clients.jedis.csc.CacheConfig;
import redis.clients.jedis.csc.CacheFactory;
import redis.clients.jedis.csc.DefaultCacheable;

import java.util.List;

/**
 * Demo: Jedis client-side caching (near cache) using RESP3 and CacheConfig.
 * Requires Jedis >= 5.2.0.
 */
@Component
public class JedisCSC {

    @Value("${redis.host:localhost}") private String host;
    @Value("${redis.port:6379}") private int port;
    @Value("${redis.password:}") private String password;
    @Value("${redis.csc.prefix:hot:}") private String cscPrefix;

    private volatile UnifiedJedis client;
    private volatile Cache cache;

    /** Lazily create a UnifiedJedis with client-side caching enabled, scoped to redis.csc.prefix. */
    public UnifiedJedis getClient() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    HostAndPort ep = new HostAndPort(host, port);
                    DefaultJedisClientConfig.Builder b = DefaultJedisClientConfig.builder()
                            .protocol(RedisProtocol.RESP3);
                    if (password != null && !password.isEmpty()) b.password(password);
                    DefaultJedisClientConfig cfg = b.build();

                    CacheConfig cacheCfg = CacheConfig.builder()
                            .maxSize(1_000)
                            .cacheable(new DefaultCacheable() {
                                @Override
                                public boolean isCacheable(ProtocolCommand command, List<Object> keys) {
                                    boolean defaultCmd = isDefaultCacheableCommand(command);
                                    if (!defaultCmd) return false;
                                    if (keys == null || keys.isEmpty()) return false;
                                    for (Object k : keys) {
                                        String s = (k instanceof String) ? (String) k : String.valueOf(k);
                                        if (!s.startsWith(cscPrefix)) return false;
                                    }
                                    return true;
                                }
                            })
                            .build();
                    cache = CacheFactory.getCache(cacheCfg);
                    client = new UnifiedJedis(ep, cfg, cache);
                    System.out.println("[JedisCSC] RESP3 near-cache enabled; prefix='" + cscPrefix + "'");
                }
            }
        }
        return client;
    }


    /** Tiny metrics snapshot (delegates to Jedis cache stats). */
    public String metrics() {
        return (cache != null && cache.getStats() != null) ? cache.getStats().toString() : "uninitialized";
    }

    @PreDestroy
    public void shutdown() {
        if (client != null) {
            try { client.close(); } catch (Exception ignore) {}
        }
    }
}
