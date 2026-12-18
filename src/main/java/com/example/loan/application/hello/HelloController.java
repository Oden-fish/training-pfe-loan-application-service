package com.example.loan.application.hello;

import com.example.loan.application.feature.FeatureFlags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class HelloController {

  static final String SERVICE_NAME = "loan-application-service";

  private static final Logger log = LoggerFactory.getLogger(HelloController.class);

  private final GreetingRepository greetingRepository;
  private final HelloEventPublisher eventPublisher;
  private final FeatureFlags featureFlags;

  public HelloController(
      GreetingRepository greetingRepository,
      HelloEventPublisher eventPublisher,
      FeatureFlags featureFlags) {
    this.greetingRepository = greetingRepository;
    this.eventPublisher = eventPublisher;
    this.featureFlags = featureFlags;
  }

  /** DB から読む(PostgreSQL への接続の確認)。 */
  @GetMapping("/hello")
  public HelloResponse hello() {
    return new HelloResponse(SERVICE_NAME, greetingRepository.findMessage());
  }

  /** イベントを送る(Kafka、または Dapr の pub/sub への接続の確認)。 */
  @PostMapping("/hello/events")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public HelloEvent publishEvent(@RequestBody HelloEventRequest request) {
    if (request.message() == null || request.message().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message is required");
    }
    // 画面でフォームを隠すだけでなく、API でも受付を止める(画面を通らずに呼ばれることがあるため)
    if (!featureFlags.applicationsOpen()) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "applications are closed (feature flag " + FeatureFlags.APPLICATIONS_OPEN + " is off)");
    }
    return eventPublisher.publish(request.message());
  }

  @ExceptionHandler(EventPublishException.class)
  ProblemDetail handleEventPublishException(EventPublishException e) {
    log.error("イベントを送れませんでした", e);
    return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
  }

  public record HelloResponse(String service, String message) {}

  public record HelloEventRequest(String message) {}
}
