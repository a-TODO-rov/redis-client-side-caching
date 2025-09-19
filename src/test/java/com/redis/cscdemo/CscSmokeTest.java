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

  @Autowired JedisCSC jedisCSC;
  @Autowired LettuceCSC lettuceCSC;

  @Test
  void jedisSmoke() {
    UnifiedJedis j = jedisCSC.getClient();
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(j.ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }

    String key = "hot:j:" + UUID.randomUUID();
    String val = "v-" + UUID.randomUUID();

    j.set(key, val);
    String first = j.get(key);
    String second = j.get(key);

    assertThat(first).isEqualTo(val);
    assertThat(second).isEqualTo(val);
  }


  @Test
  void jedisInvalidation() throws Exception {
    UnifiedJedis j = jedisCSC.getClient();
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(j.ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }
    String key = "hot:j:" + UUID.randomUUID();
    j.set(key, "v1");
    j.get(key); // prime cache
    j.set(key, "v2");
    Thread.sleep(500); // wait for server invalidation
    assertThat(j.get(key)).isEqualTo("v2");
  }

  @Test
  void lettuceSmoke() {
    var frontend = lettuceCSC.getFrontend();
    var conn = lettuceCSC.getConnection();
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(conn.sync().ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }

    String key = "hot:l:" + UUID.randomUUID();
    String val = "v-" + UUID.randomUUID();

    conn.sync().set(key, val);

    String first = frontend.get(key, () -> conn.sync().get(key));
    String second = frontend.get(key, () -> { throw new IllegalStateException("should be cached"); });

    assertThat(first).isEqualTo(val);
    assertThat(second).isEqualTo(val);
  }

  @Test
  void lettuceInvalidation() throws Exception {
    var frontend = lettuceCSC.getFrontend();
    var conn = lettuceCSC.getConnection();
    try { Assumptions.assumeTrue("PONG".equalsIgnoreCase(conn.sync().ping())); } catch (Exception e) { Assumptions.assumeTrue(false, "No local Redis"); }
    String key = "hot:l:" + UUID.randomUUID();
    conn.sync().set(key, "v1");
    frontend.get(key, () -> conn.sync().get(key));
    conn.sync().set(key, "v2");
    Thread.sleep(500);
    assertThat(frontend.get(key, () -> conn.sync().get(key))).isEqualTo("v2");
  }
}

