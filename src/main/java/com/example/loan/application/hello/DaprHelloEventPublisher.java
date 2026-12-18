package com.example.loan.application.hello;

import io.dapr.client.DaprClient;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Hello World のイベントを Dapr の pub/sub に送る(プロファイル {@code dapr}。Ch7)。
 *
 * <p>アプリは Kafka を知らない。送り先は Dapr の Component(pub/sub の名前)で決まり、プラットフォームチームが用意する。 Dapr はデータを
 * CloudEvents(structured モード)で包むので、種類と ID と送信元はメタデータで指定する。
 */
@Component
@Profile("dapr")
public class DaprHelloEventPublisher implements HelloEventPublisher {

  /** サイドカーの応答を待つ時間。Kafka に直接送るときと合わせる。 */
  private static final Duration SEND_TIMEOUT = Duration.ofSeconds(12);

  private final DaprClient daprClient;
  private final String pubsubName;
  private final String topic;

  public DaprHelloEventPublisher(
      DaprClient daprClient,
      @Value("${loan.events.pubsub-name}") String pubsubName,
      @Value("${loan.events.topic}") String topic) {
    this.daprClient = daprClient;
    this.pubsubName = pubsubName;
    this.topic = topic;
  }

  @Override
  public HelloEvent publish(String message) {
    var event = new HelloEvent(UUID.randomUUID().toString(), EVENT_TYPE, message);
    // CloudEvents の属性のうち、Dapr が自動で決める id、type、source を上書きする
    var metadata =
        Map.of(
            "cloudevent.id", event.id(),
            "cloudevent.type", event.type(),
            "cloudevent.source", EVENT_SOURCE);
    try {
      daprClient
          .publishEvent(pubsubName, topic, Map.of("message", message), metadata)
          .block(SEND_TIMEOUT);
    } catch (RuntimeException e) {
      // サイドカーに接続できない、pub/sub の Component が無い、時間切れなど
      throw new EventPublishException("failed to send an event to Dapr", e);
    }
    return event;
  }
}
