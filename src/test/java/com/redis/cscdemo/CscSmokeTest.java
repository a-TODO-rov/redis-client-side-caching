package com.redis.cscdemo;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import redis.clients.jedis.UnifiedJedis;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CscSmokeTest {

  @Autowired UnifiedJedis jedis;
  @Autowired io.lettuce.core.support.caching.CacheFrontend<String,String> lettuceFrontend;
  @Autowired io.lettuce.core.api.StatefulRedisConnection<String,String> lettuceConn;

  @Test
  void jedisSmoke() {
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(jedis.ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }

    String key = "hot:j:" + UUID.randomUUID();
    String val = "v-" + UUID.randomUUID();

    jedis.set(key, val);
    String first = jedis.get(key);
    String second = jedis.get(key);

    assertThat(first).isEqualTo(val);
    assertThat(second).isEqualTo(val);
  }

  @Test
  void jedisInvalidation() throws Exception {
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(jedis.ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }
    String key = "hot:j:" + UUID.randomUUID();
    jedis.set(key, "v1");
    jedis.get(key); // prime cache
    jedis.set(key, "v2");
    Thread.sleep(500); // wait for server invalidation
    assertThat(jedis.get(key)).isEqualTo("v2");
  }

  @Test
  void lettuceSmoke() {
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(lettuceConn.sync().ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }

    String key = "hot:l:" + UUID.randomUUID();
    String val = "v-" + UUID.randomUUID();

    lettuceConn.sync().set(key, val);

    String first = lettuceFrontend.get(key, () -> lettuceConn.sync().get(key));
    String second = lettuceFrontend.get(key, () -> { throw new IllegalStateException("should be cached"); });

    assertThat(first).isEqualTo(val);
    assertThat(second).isEqualTo(val);
  }

  @Test
  void lettuceInvalidation() throws Exception {
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(lettuceConn.sync().ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }
    String key = "hot:l:" + UUID.randomUUID();
    lettuceConn.sync().set(key, "v1");
    lettuceFrontend.get(key, () -> lettuceConn.sync().get(key));
    lettuceConn.sync().set(key, "v2");
    Thread.sleep(500);
    assertThat(lettuceFrontend.get(key, () -> lettuceConn.sync().get(key))).isEqualTo("v2");
  }
}

