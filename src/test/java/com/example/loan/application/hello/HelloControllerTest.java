package com.example.loan.application.hello;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.kafka.KafkaException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** コントローラーだけの単体テスト。DB と Kafka は使わず、モックにする。 */
@WebMvcTest(HelloController.class)
class HelloControllerTest {

  @Autowired private MockMvcTester mvc;

  @MockitoBean private GreetingRepository greetingRepository;

  @MockitoBean private HelloEventPublisher eventPublisher;

  @Test
  void returnsGreeting() {
    given(greetingRepository.findMessage()).willReturn("Hello, Test");

    assertThat(mvc.get().uri("/hello"))
        .hasStatusOk()
        .bodyJson()
        .isLenientlyEqualTo(
            """
            {"service": "loan-application-service", "message": "Hello, Test"}
            """);
  }

  @Test
  void publishesEvent() {
    given(eventPublisher.publish("Hello, Kafka"))
        .willReturn(new HelloEvent("evt-1", "loan.hello.v1", "Hello, Kafka"));

    assertThat(postEvent("{\"message\": \"Hello, Kafka\"}"))
        .hasStatus(HttpStatus.ACCEPTED)
        .bodyJson()
        .isLenientlyEqualTo(
            """
            {"id": "evt-1", "type": "loan.hello.v1", "message": "Hello, Kafka"}
            """);
  }

  @Test
  void rejectsBlankMessage() {
    assertThat(postEvent("{\"message\": \" \"}")).hasStatus(HttpStatus.BAD_REQUEST);
  }

  @Test
  void returns503WhenKafkaIsUnavailable() {
    given(eventPublisher.publish("Hello, Kafka")).willThrow(new KafkaException("down"));

    assertThat(postEvent("{\"message\": \"Hello, Kafka\"}"))
        .hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
  }

  private MvcTestResult postEvent(String body) {
    return mvc.post()
        .uri("/hello/events")
        .contentType(MediaType.APPLICATION_JSON)
        .content(body)
        .exchange();
  }
}
