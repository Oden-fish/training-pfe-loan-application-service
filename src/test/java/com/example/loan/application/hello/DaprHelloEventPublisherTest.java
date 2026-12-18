package com.example.loan.application.hello;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import io.dapr.client.DaprClient;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;

/** Dapr のサイドカーは使わず、DaprClient をモックにして、送る内容を確認する。 */
class DaprHelloEventPublisherTest {

  private final DaprClient daprClient = mock(DaprClient.class);
  private final DaprHelloEventPublisher publisher =
      new DaprHelloEventPublisher(daprClient, "loan-pubsub", "loan-application-events");

  @Test
  @SuppressWarnings("unchecked")
  void publishesCloudEventAttributesAsMetadata() {
    given(
            daprClient.publishEvent(
                eq("loan-pubsub"), eq("loan-application-events"), any(), anyMap()))
        .willReturn(Mono.empty());

    var event = publisher.publish("Hello, Dapr");

    ArgumentCaptor<Map<String, String>> metadata = ArgumentCaptor.forClass(Map.class);
    then(daprClient)
        .should()
        .publishEvent(
            eq("loan-pubsub"),
            eq("loan-application-events"),
            eq(Map.of("message", "Hello, Dapr")),
            metadata.capture());
    assertThat(metadata.getValue())
        .containsEntry("cloudevent.id", event.id())
        .containsEntry("cloudevent.type", "loan.hello.v1")
        .containsEntry("cloudevent.source", "/loan-application-service");
    assertThat(event.type()).isEqualTo("loan.hello.v1");
    assertThat(event.message()).isEqualTo("Hello, Dapr");
  }

  @Test
  void wrapsFailures() {
    given(daprClient.publishEvent(any(), any(), any(), anyMap()))
        .willReturn(Mono.error(new IllegalStateException("sidecar is down")));

    assertThatThrownBy(() -> publisher.publish("Hello, Dapr"))
        .isInstanceOf(EventPublishException.class);
  }
}
