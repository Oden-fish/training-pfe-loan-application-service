package com.example.loan.application.hello;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

  static final String SERVICE_NAME = "loan-application-service";

  private final GreetingRepository greetingRepository;

  public HelloController(GreetingRepository greetingRepository) {
    this.greetingRepository = greetingRepository;
  }

  @GetMapping("/hello")
  public HelloResponse hello() {
    return new HelloResponse(SERVICE_NAME, greetingRepository.findMessage());
  }

  public record HelloResponse(String service, String message) {}
}
