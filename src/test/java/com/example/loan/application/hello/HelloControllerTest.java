package com.example.loan.application.hello;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** コントローラーだけの単体テスト。DB は使わず、リポジトリをモックにする。 */
@WebMvcTest(HelloController.class)
class HelloControllerTest {

  @Autowired private MockMvcTester mvc;

  @MockitoBean private GreetingRepository greetingRepository;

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
}
