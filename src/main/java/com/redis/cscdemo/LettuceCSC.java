package com.redis.cscdemo;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.lettuce.core.RedisClient;
import io.lettuce.core.TrackingArgs;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.support.caching.CacheAccessor;
import io.lettuce.core.support.caching.CacheFrontend;
import io.lettuce.core.support.caching.ClientSideCaching;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Demo: Lettuce server-assisted client-side caching (near cache) via CLIENT TRACKING.
 * Works with Redis 6+; RESP3 recommended.
 */
@Component
public class LettuceCSC {

    @Value("${redis.host:localhost}") private String host;
    @Value("${redis.port:6379}") private int port;
    @Value("${redis.password:}") private String password;
    @Value("${redis.csc.prefix:hot:}") private String cscPrefix;

    private volatile RedisClient client;
    private volatile StatefulRedisConnection<String, String> connection;
    private volatile CacheFrontend<String, String> frontend;
    private volatile CountingMap local;

    /** Lazily build a ClientSideCaching frontend backed by a local map. */
    public CacheFrontend<String, String> getFrontend() {
        if (frontend == null) {
            synchronized (this) {
                if (frontend == null) {
                    local = new CountingMap();
                    String uri = (password == null || password.isEmpty())
                            ? String.format("redis://%s:%d", host, port)
                            : String.format("redis://:%s@%s:%d", password, host, port);
                    client = RedisClient.create(uri);
                    connection = client.connect();
                    frontend = ClientSideCaching.enable(
                            CacheAccessor.forMap(local),
                            connection,
                            TrackingArgs.Builder.enabled().bcast().prefixes(cscPrefix)
                    );
                    System.out.println("[LettuceCSC] Near-cache enabled; prefix='" + cscPrefix + "'");
                }
            }
        }
        return frontend;
    }

    /** Expose the connection for tests/demo loaders that fetch from Redis. */
    public StatefulRedisConnection<String, String> getConnection() {
        getFrontend();
        return connection;
    }

    /** Tiny metrics snapshot from local map wrapper. */
    public String metrics() {
        if (local == null) return "uninitialized";
        return String.format("hits=%d, misses=%d, invalidations=%d, size=%d",
                local.hits.sum(), local.misses.sum(), local.invalidations.sum(), local.size());
    }

    /** Wrapper map to count hits/misses/invalidations used by ClientSideCaching. */
    static class CountingMap extends ConcurrentHashMap<String, String> {
        final LongAdder hits = new LongAdder();
        final LongAdder misses = new LongAdder();
        final LongAdder invalidations = new LongAdder();
        @Override public String get(Object key) {
            String v = super.get(key);
            if (v == null) misses.increment(); else hits.increment();
            return v;
        }
        @Override public String remove(Object key) {
            String v = super.remove(key);
            invalidations.increment();
            return v;
        }
    }


    @PreDestroy
    public void shutdown() {
        if (frontend != null) try { frontend.close(); } catch (Exception ignore) {}
        if (connection != null) try { connection.close(); } catch (Exception ignore) {}
        if (client != null) try { client.shutdown(); } catch (Exception ignore) {}
    }
}
