package com.example.loan.application;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** テストで使う依存サービス。Testcontainers がテストのときにコンテナを起動し、 {@code @ServiceConnection} が接続先を自動で設定する。 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  /**
   * イメージのタグは training-pfe-workshop の versions.env(POSTGRES_VERSION)と compose.yaml に合わせる。
   *
   * <p>名前は {@code docker.io/library/} を付けない短い形で書く。PostgreSQLContainer は名前が {@code postgres}
   * と一致するかを確かめるため、付けると互換性のエラーになる。
   */
  static final String POSTGRES_IMAGE = "postgres:19.0";

  /** イメージのタグは versions.env(KAFKA_VERSION)と compose.yaml に合わせる。 */
  static final String KAFKA_IMAGE = "apache/kafka:4.3.2";

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgresContainer() {
    return new PostgreSQLContainer(POSTGRES_IMAGE);
  }

  @Bean
  @ServiceConnection
  KafkaContainer kafkaContainer() {
    return new KafkaContainer(KAFKA_IMAGE);
  }
}
