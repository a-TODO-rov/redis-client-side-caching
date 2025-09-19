package com.redis.cscdemo;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class DemoRunner implements CommandLineRunner {

  private final JedisCSC jedis;
  private final LettuceCSC lettuce;

  public DemoRunner(JedisCSC jedis, LettuceCSC lettuce) {
    this.jedis = jedis;
    this.lettuce = lettuce;
  }

  @Override
  public void run(String... args) {
    // Try Jedis
    try {
      var j = jedis.getClient();
      if (!"PONG".equalsIgnoreCase(j.ping())) return;
      String key = "hot:demo:j:" + UUID.randomUUID();
      j.set(key, "v1");
      String a = j.get(key); // miss -> load
      String b = j.get(key); // hit
      System.out.println("[DemoRunner] Jedis: a=" + a + ", b=" + b);
      System.out.println("[DemoRunner] Jedis metrics: " + jedis.metrics());
    } catch (Exception ignored) { }

    // Try Lettuce
    try {
      var conn = lettuce.getConnection();
      if (!"PONG".equalsIgnoreCase(conn.sync().ping())) return;
      String key = "hot:demo:l:" + UUID.randomUUID();
      conn.sync().set(key, "v1");
      var csc = lettuce.getFrontend();
      String a = csc.get(key, () -> conn.sync().get(key));
      String b = csc.get(key, () -> { throw new IllegalStateException("should be cached"); });
      System.out.println("[DemoRunner] Lettuce: a=" + a + ", b=" + b);
      System.out.println("[DemoRunner] Lettuce metrics: " + lettuce.metrics());
    } catch (Exception ignored) { }
  }
}

