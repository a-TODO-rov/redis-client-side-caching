package com.redis.cscdemo;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.UUID;

import redis.clients.jedis.UnifiedJedis;
import redis.clients.jedis.csc.Cache;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.support.caching.CacheFrontend;
import com.redis.cscdemo.config.LettuceCSCConfig.CountingMap;

@Component
public class DemoRunner implements CommandLineRunner {

    private final UnifiedJedis jedis;

    private final Cache jedisCache;

    private final StatefulRedisConnection<String, String> lettuceConn;

    private final CacheFrontend<String, String> lettuceFrontend;

    private final CountingMap lettuceLocal;

    public DemoRunner(UnifiedJedis jedis, Cache jedisCache, StatefulRedisConnection<String, String> lettuceConn,
            CacheFrontend<String, String> lettuceFrontend, CountingMap lettuceLocal) {
        this.jedis = jedis;
        this.jedisCache = jedisCache;
        this.lettuceConn = lettuceConn;
        this.lettuceFrontend = lettuceFrontend;
        this.lettuceLocal = lettuceLocal;
    }

    @Override
    public void run(String... args) {
        // Try Jedis
        System.out.println("--- JEDIS ---");
        try {

            if (!"PONG".equalsIgnoreCase(jedis.ping()))
                return;
            String key = "hot:demo:j:" + UUID.randomUUID();
            jedis.set(key, "v1");
            String a = jedis.get(key); // miss -> load
            String b = jedis.get(key); // hit
            System.out.println("[DemoRunner] Jedis: a=" + a + ", b=" + b);
            int nJ = 10;
            for (int i = 0; i < nJ; i++) {
                jedis.get(key);
            }
            System.out.println("[DemoRunner] Jedis: extra gets=" + nJ);
            System.out.println("[DemoRunner] Jedis CSC stats: " + jedisCache.getStats());

        } catch (Exception ignored) {
        }

        System.out.println();
        System.out.println("--- LETTUCE ---");
        // Try Lettuce
        try {
            if (!"PONG".equalsIgnoreCase(lettuceConn.sync().ping()))
                return;
            String key = "hot:demo:l:" + UUID.randomUUID();
            lettuceConn.sync().set(key, "v1");
            String a = lettuceFrontend.get(key, () -> lettuceConn.sync().get(key));
            String b = lettuceFrontend.get(key, () -> {
                throw new IllegalStateException("should be cached");
            });
            System.out.println("[DemoRunner] Lettuce: a=" + a + ", b=" + b);

            int nL = 10;
            for (int i = 0; i < nL; i++) {
                lettuceFrontend.get(key, () -> {
                    throw new IllegalStateException("should be cached");
                });
            }
            System.out.println("[DemoRunner] Lettuce: extra gets=" + nL);
            System.out.println(String.format("[DemoRunner] Lettuce CSC stats: hits=%d, misses=%d, invalidations=%d, size=%d",
                    lettuceLocal.hits.sum(), lettuceLocal.misses.sum(), lettuceLocal.invalidations.sum(), lettuceLocal.size()));

        } catch (Exception ignored) {
        }
    }

}
