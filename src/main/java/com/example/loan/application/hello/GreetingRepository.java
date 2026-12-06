package com.example.loan.application.hello;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Flyway のマイグレーション(V1__create_greeting.sql)で作ったテーブルからあいさつ文を読む。 */
@Repository
public class GreetingRepository {

  private final JdbcClient jdbcClient;

  public GreetingRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  public String findMessage() {
    return jdbcClient.sql("SELECT message FROM greeting WHERE id = 1").query(String.class).single();
  }
}
