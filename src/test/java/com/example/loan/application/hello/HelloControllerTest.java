package com.example.loan.application.hello;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.example.loan.application.feature.FeatureFlags;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** コントローラーだけの単体テスト。DB、イベントの送信、機能フラグはモックにする。 */
@WebMvcTest(HelloController.class)
class HelloControllerTest {

  @Autowired private MockMvcTester mvc;

  @MockitoBean private GreetingRepository greetingRepository;

  @MockitoBean private HelloEventPublisher eventPublisher;

  @MockitoBean private FeatureFlags featureFlags;

  @BeforeEach
  void openApplications() {
    given(featureFlags.applicationsOpen()).willReturn(true);
  }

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
  void returns503WhenEventCannotBeSent() {
    given(eventPublisher.publish("Hello, Kafka"))
        .willThrow(new EventPublishException("down", new RuntimeException()));

    assertThat(postEvent("{\"message\": \"Hello, Kafka\"}"))
        .hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void returns503WhenApplicationsAreClosed() {
    given(featureFlags.applicationsOpen()).willReturn(false);

    assertThat(postEvent("{\"message\": \"Hello, Kafka\"}"))
        .hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    then(eventPublisher).shouldHaveNoInteractions();
  }

  private MvcTestResult postEvent(String body) {
    return mvc.post()
        .uri("/hello/events")
        .contentType(MediaType.APPLICATION_JSON)
        .content(body)
        .exchange();
  }
}
