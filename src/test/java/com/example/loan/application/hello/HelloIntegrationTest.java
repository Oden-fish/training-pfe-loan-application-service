package com.example.loan.application.hello;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.loan.application.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** アプリ全体を起動するテスト。Testcontainers で PostgreSQL を起動し、Flyway のマイグレーションが適用された DB から読めることを確認する。 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HelloIntegrationTest {

  @Autowired private MockMvcTester mvc;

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
}
