package com.example.loan.application.hello;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.loan.application.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.testcontainers.kafka.KafkaContainer;

/** アプリ全体を起動するテスト。Testcontainers で PostgreSQL と Kafka を起動し、DB から読めることと、Kafka に送れることを確認する。 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HelloIntegrationTest {

  @Autowired private MockMvcTester mvc;

  @Autowired private KafkaContainer kafka;

  @Value("${loan.events.topic}")
  private String topic;

  @Test
  void returnsGreetingFromDatabase() {
    assertThat(mvc.get().uri("/hello"))
        .hasStatusOk()
        .bodyJson()
        .isLenientlyEqualTo(
            """
            {"service": "loan-application-service", "message": "Hello, World"}
            """);
  }

  @Test
  void healthIsUp() {
    assertThat(mvc.get().uri("/actuator/health"))
        .hasStatusOk()
        .bodyJson()
        .extractingPath("$.status")
        .isEqualTo("UP");
  }

  @Test
  void publishesCloudEventToKafka() {
    assertThat(
            mvc.post()
                .uri("/hello/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\": \"Hello, Kafka\"}"))
        .hasStatus(HttpStatus.ACCEPTED);

    var record = readFirstRecord();
    assertThat(record.value()).isEqualTo("{\"message\":\"Hello, Kafka\"}");
    assertThat(header(record, "ce_specversion")).isEqualTo("1.0");
    assertThat(header(record, "ce_type")).isEqualTo("loan.hello.v1");
    assertThat(header(record, "ce_source")).isEqualTo("/loan-application-service");
    assertThat(header(record, "ce_id")).isEqualTo(record.key());
    assertThat(header(record, "content-type")).isEqualTo("application/json");
  }

  private ConsumerRecord<String, String> readFirstRecord() {
    Map<String, Object> config =
        Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
            ConsumerConfig.GROUP_ID_CONFIG, "hello-integration-test",
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
    try (var consumer =
        new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
      consumer.subscribe(List.of(topic));
      var deadline = Instant.now().plusSeconds(30);
      while (Instant.now().isBefore(deadline)) {
        var records = consumer.poll(Duration.ofSeconds(1));
        if (!records.isEmpty()) {
          return records.iterator().next();
        }
      }
    }
    throw new AssertionError("イベントが届きませんでした");
  }

  private static String header(ConsumerRecord<String, String> record, String name) {
    return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
  }
}
