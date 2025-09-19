package com.redis.cscdemo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.lettuce.core.RedisClient;
import io.lettuce.core.TrackingArgs;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.support.caching.CacheAccessor;
import io.lettuce.core.support.caching.CacheFrontend;
import io.lettuce.core.support.caching.ClientSideCaching;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

@Configuration
public class LettuceCSCConfig {

    @Value("${redis.host:localhost}")
    private String host;
    @Value("${redis.port:6379}")
    private int port;
    @Value("${redis.password:}")
    private String password;
    @Value("${redis.csc.prefix:hot:}")
    private String cscPrefix;

    @Bean(destroyMethod = "shutdown")
    public RedisClient lettuceClient() {
        String uri = (password == null || password.isEmpty())
                ? String.format("redis://%s:%d", host, port)
                : String.format("redis://:%s@%s:%d", password, host, port);
        return RedisClient.create(uri);
    }

    @Bean(destroyMethod = "close")
    public StatefulRedisConnection<String, String> lettuceConnection(RedisClient lettuceClient) {
        return lettuceClient.connect();
    }

    @Bean
    public CountingMap lettuceLocalCountingMap() {
        return new CountingMap();
    }

    @Bean(destroyMethod = "close")
    public CacheFrontend<String, String> lettuceFrontend(StatefulRedisConnection<String, String> connection,
            CountingMap local) {
        return ClientSideCaching.enable(CacheAccessor.forMap(local), connection,
                TrackingArgs.Builder.enabled().bcast().prefixes(cscPrefix));
    }

    /** Lightweight counting wrapper for local near-cache map. */
    public static class CountingMap extends ConcurrentHashMap<String, String> {

        public final LongAdder hits = new LongAdder();

        public final LongAdder misses = new LongAdder();

        public final LongAdder invalidations = new LongAdder();

        @Override
        public String get(Object key) {
            String v = super.get(key);
            if (v == null)
                misses.increment();
            else
                hits.increment();
            return v;
        }

        @Override
        public String remove(Object key) {
            String v = super.remove(key);
            invalidations.increment();
            return v;
        }

    }

}

