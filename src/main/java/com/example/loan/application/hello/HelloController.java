package com.example.loan.application.hello;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.kafka.KafkaException;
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

  public HelloController(
      GreetingRepository greetingRepository, HelloEventPublisher eventPublisher) {
    this.greetingRepository = greetingRepository;
    this.eventPublisher = eventPublisher;
  }

  /** DB から読む(PostgreSQL への接続の確認)。 */
  @GetMapping("/hello")
  public HelloResponse hello() {
    return new HelloResponse(SERVICE_NAME, greetingRepository.findMessage());
  }

  /** イベントを送る(Kafka への接続の確認)。 */
  @PostMapping("/hello/events")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public HelloEvent publishEvent(@RequestBody HelloEventRequest request) {
    if (request.message() == null || request.message().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message is required");
    }
    return eventPublisher.publish(request.message());
  }

  @ExceptionHandler(KafkaException.class)
  ProblemDetail handleKafkaException(KafkaException e) {
    log.error("Kafka にイベントを送れませんでした", e);
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.SERVICE_UNAVAILABLE, "failed to send an event to Kafka");
  }

  public record HelloResponse(String service, String message) {}

  public record HelloEventRequest(String message) {}
}
