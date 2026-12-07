package com.example.loan.application.hello;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Hello World のイベントを Kafka に送り、Kafka への接続を確認する。
 *
 * <p>形式は CloudEvents の Kafka 用の binary モード。属性は {@code ce_} で始まるヘッダーに、データ(JSON)はメッセージの値に入れる。
 */
@Component
public class HelloEventPublisher {

  static final String EVENT_TYPE = "loan.hello.v1";
  static final String EVENT_SOURCE = "/loan-application-service";

  /** application.yaml の delivery.timeout.ms(10 秒)より少し長く待つ。 */
  private static final long SEND_TIMEOUT_SECONDS = 12;

  private final KafkaTemplate<String, String> kafkaTemplate;
  private final JsonMapper jsonMapper;
  private final String topic;

  public HelloEventPublisher(
      KafkaTemplate<String, String> kafkaTemplate,
      JsonMapper jsonMapper,
      @Value("${loan.events.topic}") String topic) {
    this.kafkaTemplate = kafkaTemplate;
    this.jsonMapper = jsonMapper;
    this.topic = topic;
  }

  /**
   * イベントを送り、Kafka が受け取るまで待つ。
   *
   * @throws KafkaException Kafka に送れなかったとき
   */
  public HelloEvent publish(String message) {
    var event = new HelloEvent(UUID.randomUUID().toString(), EVENT_TYPE, message);
    var data = jsonMapper.writeValueAsString(Map.of("message", message));

    var record = new ProducerRecord<>(topic, event.id(), data);
    addHeader(record, "ce_specversion", "1.0");
    addHeader(record, "ce_type", event.type());
    addHeader(record, "ce_source", EVENT_SOURCE);
    addHeader(record, "ce_id", event.id());
    addHeader(record, "ce_time", Instant.now().toString());
    addHeader(record, "content-type", "application/json");

    try {
      kafkaTemplate.send(record).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new KafkaException("interrupted while sending an event", e);
    } catch (ExecutionException | TimeoutException e) {
      throw new KafkaException("failed to send an event", e);
    }
    return event;
  }

  private static void addHeader(ProducerRecord<String, String> record, String name, String value) {
    record.headers().add(name, value.getBytes(StandardCharsets.UTF_8));
  }
}
